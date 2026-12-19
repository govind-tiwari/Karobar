package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.ItemGodownStockEntity
import com.example.data.local.ItemSerialEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.GstCalculator
import com.example.ui.AppStrings
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.PartyAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tabbed Item Detail screen reproducing myBillBook's `ItemDetailFragment`:
 * stock timeline, multi-godown quantities, party-wise custom rates, serial/IMEI inventory, and margin info.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
  item: ItemEntity?,
  categories: List<CategoryEntity>,
  godowns: List<GodownEntity>,
  itemGodownStocks: List<ItemGodownStockEntity>,
  stockMovements: List<StockMovementEntity>,
  itemSerials: List<ItemSerialEntity>,
  partyItemPrices: List<PartyItemPriceEntity>,
  parties: List<PartyEntity>,
  invoices: List<InvoiceWithLines>,
  onBack: () -> Unit,
  onEditItem: () -> Unit,
  onDeleteItem: (ItemEntity) -> Unit,
  onAdjustStock: (ItemEntity, Long) -> Unit,
  onAddSerial: (itemId: String, serialNo: String) -> Unit,
  onOpenGodowns: () -> Unit,
  strings: AppStrings,
) {
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var showAdjustDialog by remember { mutableStateOf(false) }
  var showAddSerialDialog by remember { mutableStateOf(false) }

  if (item == null) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text("Item Detail") },
          navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        )
      }
    ) { pad ->
      Column(modifier = Modifier.padding(pad).padding(16.dp)) {
        EmptyLedgerCard(title = "Item not found", subtitle = "This item may have been deleted.")
      }
    }
    return
  }

  val itemMovements = remember(stockMovements, item.id) {
    stockMovements.filter { it.itemId == item.id && !it.deleted }.sortedByDescending { it.occurredAtMs }
  }
  val itemGodowns = remember(itemGodownStocks, item.id) {
    itemGodownStocks.filter { it.itemId == item.id && !it.deleted }
  }
  val serials = remember(itemSerials, item.id) {
    itemSerials.filter { it.itemId == item.id && !it.deleted }
  }
  val customPrices = remember(partyItemPrices, item.id) {
    partyItemPrices.filter { it.itemId == item.id && !it.deleted }
  }
  val categoryName = remember(categories, item.categoryId) {
    categories.firstOrNull { it.id == item.categoryId }?.name.orEmpty()
  }
  val totalSoldQtyMilli = remember(invoices, item.id) {
    invoices.filter { !it.invoice.deleted && it.invoice.status != "CANCELLED" && it.invoice.voucherType == "SALES_INVOICE" }
      .flatMap { it.lines }
      .filter { it.itemId == item.id }
      .sumOf { it.qtyMilli }
  }
  val isLowStock = item.itemType == "PRODUCT" && item.stockQtyMilli <= item.lowStockAlertMilli

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(item.name, maxLines = 1) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        },
        actions = {
          IconButton(onClick = onEditItem, modifier = Modifier.testTag("edit_item_detail_btn")) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit Item")
          }
          IconButton(onClick = { onDeleteItem(item); onBack() }) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Item", tint = MaterialTheme.colorScheme.error)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        top = innerPadding.calculateTopPadding() + 10.dp,
        bottom = innerPadding.calculateBottomPadding() + 24.dp,
        start = 16.dp,
        end = 16.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              PartyAvatarBadge(name = item.name, size = 40.dp, tintColor = MaterialTheme.colorScheme.primary)
              Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  StatusPill(
                    text = item.itemType,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                  )
                  if (categoryName.isNotBlank()) {
                    StatusPill(
                      text = categoryName,
                      containerColor = MaterialTheme.colorScheme.surfaceVariant,
                      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (item.hsnSac.isNotBlank()) {
                    StatusPill(
                      text = "HSN ${item.hsnSac}",
                      containerColor = ledgerColors.gstContainer,
                      contentColor = ledgerColors.onGstContainer,
                    )
                  }
                }
              }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("Sales Price", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${GstCalculator.formatInr(item.salePricePaise)} / ${item.unit}", style = TabularMoneyLarge)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Purchase Price", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                  if (item.purchasePricePaise > 0L) GstCalculator.formatInr(item.purchasePricePaise) else "Not set",
                  style = TabularMoneyMedium,
                )
              }
            }

            if (item.itemType == "PRODUCT") {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StatusPill(
                  text = "Current Stock: ${GstCalculator.formatQty(item.stockQtyMilli)} ${item.unit}",
                  containerColor = if (isLowStock) ledgerColors.payContainer else ledgerColors.collectContainer,
                  contentColor = if (isLowStock) ledgerColors.onPayContainer else ledgerColors.onCollectContainer,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  OutlinedButton(
                    onClick = { showAdjustDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("open_adjust_stock_dialog_btn"),
                  ) {
                    Icon(Icons.Filled.Inventory2, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Adjust Stock")
                  }
                }
              }
            }
          }
        }
      }

      item {
        val tabs = listOf("Timeline (${itemMovements.size})", "Godowns (${itemGodowns.size})", "Party Rates (${customPrices.size})", "Serials (${serials.size})", "Info & Margin")
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
          tabs.forEachIndexed { idx, label ->
            Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
          }
        }
      }

      when (selectedTab) {
        0 -> {
          if (itemMovements.isEmpty()) {
            item {
              EmptyLedgerCard(title = "No stock movements yet", subtitle = "Sales, purchases, and manual adjustments appear here.")
            }
          } else {
            items(itemMovements, key = { it.id }) { mov ->
              val isAdd = mov.qtyDeltaMilli >= 0L
              FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(mov.movementType.replace("_", " "), style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${dateFmt.format(Date(mov.occurredAtMs))}${if (mov.remarks.isNotBlank()) " • ${mov.remarks}" else ""}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    "${if (isAdd) "+" else ""}${GstCalculator.formatQty(mov.qtyDeltaMilli)} ${item.unit}",
                    style = TabularMoneyMedium,
                    color = if (isAdd) ledgerColors.collect else ledgerColors.pay,
                  )
                }
              }
            }
          }
        }
        1 -> {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              OutlinedButton(onClick = onOpenGodowns, shape = RoundedCornerShape(8.dp)) {
                Icon(Icons.Filled.Warehouse, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.transferStock)
              }
            }
          }
          if (itemGodowns.isEmpty()) {
            item {
              EmptyLedgerCard(title = "No godown breakdown", subtitle = "Stock is currently tracked at the default primary warehouse.")
            }
          } else {
            items(itemGodowns, key = { it.id }) { gs ->
              val gName = godowns.firstOrNull { it.id == gs.godownId }?.name ?: "Godown"
              FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(gName, style = MaterialTheme.typography.titleSmall)
                  Text("${GstCalculator.formatQty(gs.qtyMilli)} ${item.unit}", style = TabularMoneyMedium)
                }
              }
            }
          }
        }
        2 -> {
          if (customPrices.isEmpty()) {
            item {
              EmptyLedgerCard(title = "No party-specific rates", subtitle = "Set special prices per party inside any Party Detail screen.")
            }
          } else {
            items(customPrices, key = { it.id }) { pip ->
              val pName = parties.firstOrNull { it.id == pip.partyId }?.name ?: "Party"
              FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(pName, style = MaterialTheme.typography.titleSmall)
                  Text(GstCalculator.formatInr(pip.customPricePaise), style = TabularMoneyMedium, color = MaterialTheme.colorScheme.primary)
                }
              }
            }
          }
        }
        3 -> {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              OutlinedButton(onClick = { showAddSerialDialog = true }, shape = RoundedCornerShape(8.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Serial / IMEI")
              }
            }
          }
          if (serials.isEmpty()) {
            item { EmptyLedgerCard(title = "No serial numbers", subtitle = "Track IMEI or unit serial numbers for warranty claims.") }
          } else {
            items(serials, key = { it.id }) { sn ->
              FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(sn.serialNo, style = MaterialTheme.typography.titleSmall)
                  StatusPill(
                    text = sn.status,
                    containerColor = if (sn.status == "IN_STOCK") ledgerColors.collectContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (sn.status == "IN_STOCK") ledgerColors.onCollectContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
        4 -> {
          item {
            val marginPaise = (item.salePricePaise - item.purchasePricePaise).coerceAtLeast(0L)
            val marginPct = if (item.salePricePaise > 0L && item.purchasePricePaise > 0L) (marginPaise * 100.0) / item.salePricePaise else 0.0
            FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pricing & Compliance Summary", style = MaterialTheme.typography.titleMedium)
                InfoPair("SKU", item.sku.ifBlank { "-" })
                InfoPair("Barcode", item.barcodeValue.ifBlank { "-" })
                InfoPair("GST Rate", "${GstCalculator.formatTaxRate(item.taxRateBps)} (${if (item.taxInclusive) "Inclusive" else "Exclusive"})")
                InfoPair("MRP", if (item.mrpPaise > 0L) GstCalculator.formatInr(item.mrpPaise) else "-")
                InfoPair("Unit Margin", "${GstCalculator.formatInr(marginPaise)} (${String.format(Locale.ENGLISH, "%.1f", marginPct)}%)")
                InfoPair("Wholesale Tier", if (item.wholesalePricePaise > 0L) "${GstCalculator.formatInr(item.wholesalePricePaise)} @ ${GstCalculator.formatQty(item.wholesaleMinQtyMilli)}+ ${item.unit}" else "Not set")
                InfoPair("Alt Unit", if (item.altUnit.isNotBlank()) "1 ${item.unit} = ${GstCalculator.formatQty(item.altUnitConversionMilli)} ${item.altUnit}" else "None")
                InfoPair("Batch / Expiry", listOfNotNull(item.batchNo.takeIf { it.isNotBlank() }, item.expiryMs?.let { dateFmt.format(Date(it)) }).joinToString(" • ").ifBlank { "-" })
                InfoPair("Total Sold Qty", "${GstCalculator.formatQty(totalSoldQtyMilli)} ${item.unit}")
              }
            }
          }
        }
      }
    }
  }

  if (showAdjustDialog) {
    var qtyText by remember { mutableStateOf("1") }
    var isAddMode by remember { mutableStateOf(true) }
    AlertDialog(
      onDismissRequest = { showAdjustDialog = false },
      title = { Text("Adjust Stock • ${item.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { isAddMode = true },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null)
              Text(if (isAddMode) "Add (+)" else "Add")
            }
            OutlinedButton(
              onClick = { isAddMode = false },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.Remove, contentDescription = null)
              Text(if (!isAddMode) "Reduce (-)" else "Reduce")
            }
          }
          OutlinedTextField(
            value = qtyText,
            onValueChange = { qtyText = it },
            label = { Text("Quantity (${item.unit})") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("adjust_stock_qty_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val qtyMilli = GstCalculator.parseQtyToMilli(qtyText)
            if (qtyMilli > 0L) {
              onAdjustStock(item, if (isAddMode) qtyMilli else -qtyMilli)
              showAdjustDialog = false
            }
          },
          modifier = Modifier.testTag("confirm_adjust_stock_btn"),
        ) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showAdjustDialog = false }) { Text(strings.cancelLabel) } },
    )
  }

  if (showAddSerialDialog) {
    var serialNo by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddSerialDialog = false },
      title = { Text("Add Serial / IMEI") },
      text = {
        OutlinedTextField(
          value = serialNo,
          onValueChange = { serialNo = it },
          label = { Text("Serial / IMEI Number") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = {
          if (serialNo.isNotBlank()) {
            onAddSerial(item.id, serialNo)
            showAddSerialDialog = false
          }
        }) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showAddSerialDialog = false }) { Text(strings.cancelLabel) } },
    )
  }
}

@Composable
private fun InfoPair(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleSmall)
  }
}
