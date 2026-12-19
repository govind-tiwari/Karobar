package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.local.CategoryEntity
import com.example.data.local.ItemEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.AppUnits
import com.example.domain.GstCalculator
import com.example.domain.OfflineHsnCatalog
import com.example.pdf.BarcodeLabelGenerator
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ItemsScreen(
  items: List<ItemEntity>,
  initialFilter: String = "ALL",
  openAddSheetInitially: Boolean = false,
  onConsumeInitialFlags: () -> Unit,
  onSaveItem: (
    existingId: String?,
    name: String,
    itemType: String,
    sku: String,
    hsnSac: String,
    unit: String,
    salePricePaise: Long,
    purchasePricePaise: Long,
    taxRateBps: Int,
    taxInclusive: Boolean,
    stockQtyMilli: Long,
    lowStockAlertMilli: Long,
  ) -> Unit,
  onAdjustStock: (ItemEntity, Long) -> Unit,
  onDeleteItem: (ItemEntity) -> Unit,
  contentPadding: PaddingValues,
  business: BusinessEntity? = null,
  categories: List<CategoryEntity> = emptyList(),
  stockMovements: List<StockMovementEntity> = emptyList(),
  onSaveItemExtended: ((
    existingId: String?,
    name: String,
    itemType: String,
    sku: String,
    hsnSac: String,
    unit: String,
    salePricePaise: Long,
    purchasePricePaise: Long,
    taxRateBps: Int,
    taxInclusive: Boolean,
    stockQtyMilli: Long,
    lowStockAlertMilli: Long,
    categoryId: String,
    mrpPaise: Long,
    wholesalePricePaise: Long,
    wholesaleMinQtyMilli: Long,
    cessRateBps: Int,
    barcodeValue: String,
    altUnit: String,
    altUnitConversionMilli: Long,
    batchNo: String,
    serialTracking: Boolean,
  ) -> Unit)? = null,
  onBulkUpdateGst: (itemIds: List<String>, taxRateBps: Int) -> Unit = { _, _ -> },
  onImportItemsCsv: (String) -> Unit = {},
  onShowMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  var query by remember { mutableStateOf("") }
  var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
  var editingItem by remember { mutableStateOf<ItemEntity?>(null) }
  var showEditor by remember(openAddSheetInitially) { mutableStateOf(openAddSheetInitially) }
  var showSearchBarcode by remember { mutableStateOf(false) }
  var bulkMode by remember { mutableStateOf(false) }
  val selectedBulkIds = remember { mutableStateListOf<String>() }
  var showBulkGstDialog by remember { mutableStateOf(false) }
  var historyItem by remember { mutableStateOf<ItemEntity?>(null) }

  val csvPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (!text.isNullOrBlank()) onImportItemsCsv(text)
      }
    }

  val filtered =
    remember(items, query, filter) {
      items.filter { item ->
        val matchesQuery =
          query.isBlank() ||
            item.name.contains(query, ignoreCase = true) ||
            item.hsnSac.contains(query, ignoreCase = true) ||
            item.sku.contains(query, ignoreCase = true) ||
            item.barcodeValue.contains(query, ignoreCase = true)
        val matchesType =
          when (filter) {
            "PRODUCT" -> item.itemType == "PRODUCT"
            "SERVICE" -> item.itemType == "SERVICE"
            "LOW_STOCK" ->
              item.itemType == "PRODUCT" && item.stockQtyMilli <= item.lowStockAlertMilli
            else -> true
          }
        matchesQuery && matchesType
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
          Text("Items & Services", style = MaterialTheme.typography.headlineSmall)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = {
              if (business != null && filtered.isNotEmpty()) {
                val res = BarcodeLabelGenerator.generateAndShareBarcodeSheet(context, business, filtered)
                if (res.isFailure) onShowMessage("Label PDF error: ${res.exceptionOrNull()?.message}")
              } else {
                onShowMessage("Add items first to print barcode labels")
              }
            }) {
              Icon(Icons.Filled.Print, contentDescription = "Print Barcode Labels")
            }
            IconButton(onClick = {
              bulkMode = !bulkMode
              if (!bulkMode) selectedBulkIds.clear()
            }) {
              Icon(Icons.Filled.Checklist, contentDescription = "Bulk Edit GST")
            }
            IconButton(onClick = { csvPicker.launch("text/*") }) {
              Icon(Icons.Filled.UploadFile, contentDescription = "Import Items CSV")
            }
            FloatingActionButton(
              onClick = {
                editingItem = null
                showEditor = true
              },
              containerColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.testTag("add_item_fab"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = "Add Item")
            }
          }
        }

        if (bulkMode) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("${selectedBulkIds.size} selected", style = MaterialTheme.typography.labelLarge)
            Button(
              onClick = { showBulkGstDialog = true },
              enabled = selectedBulkIds.isNotEmpty(),
            ) { Text("Update GST Slab") }
          }
        }

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search item name, HSN/SAC, SKU, or Barcode") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            IconButton(onClick = { showSearchBarcode = true }) {
              Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan Barcode")
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("search_items_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(
            "ALL" to "All",
            "PRODUCT" to "Products",
            "SERVICE" to "Services",
            "LOW_STOCK" to "Low Stock",
          ).forEach { (key, label) ->
            FilterChip(
              selected = filter == key,
              onClick = { filter = key },
              label = { Text(label) },
            )
          }
        }
      }
    }

    if (filtered.isEmpty()) {
      item {
        EmptyLedgerCard(
          title = if (items.isEmpty()) "No items in catalogue" else "No matching items",
          subtitle = "Add products or services with HSN/SAC codes and GST slabs for 1-tap billing.",
          actionLabel = "Add First Item",
          onAction = {
            editingItem = null
            showEditor = true
          },
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }
    } else {
      items(filtered, key = { it.id }) { item ->
        val isLowStock = item.itemType == "PRODUCT" && item.stockQtyMilli <= item.lowStockAlertMilli
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier.widthIn(max = 720.dp)
              .fillMaxWidth()
              .clickable {
                if (bulkMode) {
                  if (selectedBulkIds.contains(item.id)) selectedBulkIds.remove(item.id) else selectedBulkIds.add(item.id)
                } else {
                  editingItem = item
                  showEditor = true
                }
              }
              .testTag("item_card_${item.name}"),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              if (bulkMode) {
                Checkbox(
                  checked = selectedBulkIds.contains(item.id),
                  onCheckedChange = { c -> if (c) selectedBulkIds.add(item.id) else selectedBulkIds.remove(item.id) },
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  StatusPill(
                    text = "GST ${GstCalculator.formatTaxRate(item.taxRateBps)}",
                    containerColor = ledgerColors.gstContainer,
                    contentColor = ledgerColors.onGstContainer,
                  )
                  if (item.hsnSac.isNotBlank()) {
                    StatusPill(
                      text = "HSN ${item.hsnSac}",
                      containerColor = MaterialTheme.colorScheme.surfaceVariant,
                      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = GstCalculator.formatInr(item.salePricePaise),
                  style = TabularMoneyMedium,
                )
                Text(
                  text = "per ${item.unit}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (item.itemType == "PRODUCT") {
              Spacer(modifier = Modifier.height(8.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StatusPill(
                  text = "Stock: ${GstCalculator.formatQty(item.stockQtyMilli)} ${item.unit}",
                  containerColor =
                    if (isLowStock) ledgerColors.payContainer else ledgerColors.collectContainer,
                  contentColor =
                    if (isLowStock) ledgerColors.onPayContainer else ledgerColors.onCollectContainer,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                  IconButton(onClick = { historyItem = item }) {
                    Icon(Icons.Filled.History, contentDescription = "Stock History")
                  }
                  IconButton(
                    onClick = { onAdjustStock(item, -1000L) },
                    modifier = Modifier.testTag("stock_dec_${item.name}"),
                  ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease stock by 1")
                  }
                  IconButton(
                    onClick = { onAdjustStock(item, 1000L) },
                    modifier = Modifier.testTag("stock_inc_${item.name}"),
                  ) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase stock by 1")
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showEditor) {
    ItemEditorBottomSheet(
      existing = editingItem,
      categories = categories,
      onDismiss = {
        showEditor = false
        editingItem = null
        onConsumeInitialFlags()
      },
      onDelete =
        editingItem?.let { item ->
          {
            onDeleteItem(item)
            showEditor = false
            editingItem = null
          }
        },
      onSave = { name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM ->
        onSaveItem(
          editingItem?.id,
          name,
          type,
          sku,
          hsn,
          unit,
          saleP,
          purchP,
          taxBps,
          inclusive,
          stockM,
          alertM,
        )
        showEditor = false
        editingItem = null
        onConsumeInitialFlags()
      },
      onSaveExtended = if (onSaveItemExtended != null) {
        { name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack ->
          onSaveItemExtended(
            editingItem?.id,
            name,
            type,
            sku,
            hsn,
            unit,
            saleP,
            purchP,
            taxBps,
            inclusive,
            stockM,
            alertM,
            catId,
            mrpP,
            wholeP,
            wholeMinM,
            cessBps,
            barcodeVal,
            altUnit,
            altConvM,
            batch,
            serialTrack,
          )
          showEditor = false
          editingItem = null
          onConsumeInitialFlags()
        }
      } else null,
    )
  }

  if (showSearchBarcode) {
    BarcodeScannerSheet(
      title = "Find Item by Barcode",
      onDismiss = { showSearchBarcode = false },
      onBarcodeDetected = { code ->
        query = code
        showSearchBarcode = false
      },
    )
  }

  if (showBulkGstDialog) {
    var chosenBps by remember { mutableIntStateOf(1800) }
    AlertDialog(
      onDismissRequest = { showBulkGstDialog = false },
      title = { Text("Bulk Update GST (${selectedBulkIds.size} items)") },
      text = {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          GstCalculator.gstSlabsBps.forEach { slab ->
            FilterChip(selected = chosenBps == slab, onClick = { chosenBps = slab }, label = { Text(GstCalculator.formatTaxRate(slab)) })
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          onBulkUpdateGst(selectedBulkIds.toList(), chosenBps)
          selectedBulkIds.clear()
          bulkMode = false
          showBulkGstDialog = false
        }) { Text("Apply") }
      },
      dismissButton = { TextButton(onClick = { showBulkGstDialog = false }) { Text("Cancel") } },
    )
  }

  historyItem?.let { item ->
    val itemMoves = stockMovements.filter { it.itemId == item.id }.take(30)
    val df = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH) }
    AlertDialog(
      onDismissRequest = { historyItem = null },
      title = { Text("Stock Log • ${item.name}") },
      text = {
        LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (itemMoves.isEmpty()) {
            item { Text("No stock movements recorded yet.") }
          } else {
            items(itemMoves, key = { it.id }) { m ->
              val sign = if (m.qtyDeltaMilli >= 0L) "+" else ""
              Text("${m.movementType}: $sign${GstCalculator.formatQty(m.qtyDeltaMilli)} ${item.unit} (${df.format(Date(m.occurredAtMs))})", style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { historyItem = null }) { Text("Close") } },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemEditorBottomSheet(
  existing: ItemEntity?,
  onDismiss: () -> Unit,
  onDelete: (() -> Unit)?,
  onSave: (
    name: String,
    itemType: String,
    sku: String,
    hsnSac: String,
    unit: String,
    salePricePaise: Long,
    purchasePricePaise: Long,
    taxRateBps: Int,
    taxInclusive: Boolean,
    stockQtyMilli: Long,
    lowStockAlertMilli: Long,
  ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
  categories: List<CategoryEntity> = emptyList(),
  onSaveExtended: ((
    name: String,
    itemType: String,
    sku: String,
    hsnSac: String,
    unit: String,
    salePricePaise: Long,
    purchasePricePaise: Long,
    taxRateBps: Int,
    taxInclusive: Boolean,
    stockQtyMilli: Long,
    lowStockAlertMilli: Long,
    categoryId: String,
    mrpPaise: Long,
    wholesalePricePaise: Long,
    wholesaleMinQtyMilli: Long,
    cessRateBps: Int,
    barcodeValue: String,
    altUnit: String,
    altUnitConversionMilli: Long,
    batchNo: String,
    serialTracking: Boolean,
  ) -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var itemType by remember(existing) { mutableStateOf(existing?.itemType ?: "PRODUCT") }
  var hsnSac by remember(existing) { mutableStateOf(existing?.hsnSac ?: "") }
  var sku by remember(existing) { mutableStateOf(existing?.sku ?: "") }
  var barcodeValue by remember(existing) { mutableStateOf(existing?.barcodeValue ?: "") }
  var unit by remember(existing) { mutableStateOf(existing?.unit ?: "PCS") }
  var saleRupees by remember(existing) {
    mutableStateOf(
      existing?.salePricePaise?.let { GstCalculator.paiseToPlainRupees(it) } ?: ""
    )
  }
  var purchaseRupees by remember(existing) {
    mutableStateOf(
      existing?.purchasePricePaise?.let {
        if (it == 0L) "" else GstCalculator.paiseToPlainRupees(it)
      } ?: ""
    )
  }
  var mrpRupees by remember(existing) {
    mutableStateOf(existing?.mrpPaise?.takeIf { it > 0L }?.let { GstCalculator.paiseToPlainRupees(it) } ?: "")
  }
  var wholesaleRupees by remember(existing) {
    mutableStateOf(existing?.wholesalePricePaise?.takeIf { it > 0L }?.let { GstCalculator.paiseToPlainRupees(it) } ?: "")
  }
  var wholesaleMinText by remember(existing) {
    mutableStateOf(existing?.wholesaleMinQtyMilli?.takeIf { it > 0L }?.let { GstCalculator.formatQty(it) } ?: "")
  }
  var taxBps by remember(existing) { mutableIntStateOf(existing?.taxRateBps ?: 1800) }
  var cessText by remember(existing) {
    mutableStateOf(existing?.cessRateBps?.takeIf { it > 0 }?.let { "${it / 100.0}" } ?: "")
  }
  var taxInclusive by remember(existing) { mutableStateOf(existing?.taxInclusive ?: false) }
  var stockText by remember(existing) {
    mutableStateOf(
      existing?.stockQtyMilli?.let { GstCalculator.formatQty(it) } ?: "0"
    )
  }
  var alertText by remember(existing) {
    mutableStateOf(
      existing?.lowStockAlertMilli?.let { GstCalculator.formatQty(it) } ?: "5"
    )
  }
  var categoryId by remember(existing) { mutableStateOf(existing?.categoryId ?: "") }
  var batchNo by remember(existing) { mutableStateOf(existing?.batchNo ?: "") }
  var serialTracking by remember(existing) { mutableStateOf(existing?.serialTracking ?: false) }
  var showHsnDialog by remember { mutableStateOf(false) }
  var showItemBarcodeScanner by remember { mutableStateOf(false) }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          if (existing == null) "Add Item" else "Edit Item",
          style = MaterialTheme.typography.headlineSmall,
        )
        if (onDelete != null) {
          IconButton(onClick = onDelete) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Item")
          }
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Item / Service Name *") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("item_name_input"),
      )

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("PRODUCT", "SERVICE").forEachIndexed { idx, type ->
          SegmentedButton(
            selected = itemType == type,
            onClick = { itemType = type },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
          ) {
            Text(type.lowercase().replaceFirstChar { it.uppercase() })
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = hsnSac,
          onValueChange = { hsnSac = it.take(12) },
          label = { Text(if (itemType == "SERVICE") "SAC Code" else "HSN Code") },
          trailingIcon = {
            IconButton(onClick = { showHsnDialog = true }) {
              Icon(Icons.Filled.Search, contentDescription = "Lookup HSN/SAC")
            }
          },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = unit,
          onValueChange = { unit = it.uppercase().take(10) },
          label = { Text("Unit (PCS/KG)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AppUnits.defaults.forEach { u ->
          FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = saleRupees,
          onValueChange = { saleRupees = it },
          label = { Text("Sale Price (₹) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("item_sale_price_input"),
        )
        OutlinedTextField(
          value = purchaseRupees,
          onValueChange = { purchaseRupees = it },
          label = { Text("Purchase Price (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = mrpRupees,
          onValueChange = { mrpRupees = it },
          label = { Text("MRP (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = wholesaleRupees,
          onValueChange = { wholesaleRupees = it },
          label = { Text("Wholesale ₹") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = wholesaleMinText,
          onValueChange = { wholesaleMinText = it },
          label = { Text("Min Qty") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(0.8f),
        )
      }

      Text("GST Rate Slab", style = MaterialTheme.typography.labelLarge)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        GstCalculator.gstSlabsBps.forEach { slab ->
          FilterChip(
            selected = taxBps == slab,
            onClick = { taxBps = slab },
            label = { Text(GstCalculator.formatTaxRate(slab)) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Sale Price is GST Inclusive", style = MaterialTheme.typography.bodyMedium)
        Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
      }

      if (itemType == "PRODUCT") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = stockText,
            onValueChange = { stockText = it },
            label = { Text("Opening / Current Stock") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = alertText,
            onValueChange = { alertText = it },
            label = { Text("Low Stock Alert") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = sku,
          onValueChange = { sku = it.take(40) },
          label = { Text("SKU") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = barcodeValue,
          onValueChange = { barcodeValue = it.take(40) },
          label = { Text("Barcode") },
          trailingIcon = {
            IconButton(onClick = { showItemBarcodeScanner = true }) {
              Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan")
            }
          },
          singleLine = true,
          modifier = Modifier.weight(1.2f),
        )
      }

      if (itemType == "PRODUCT") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = batchNo,
            onValueChange = { batchNo = it.take(24) },
            label = { Text("Batch No.") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = cessText,
            onValueChange = { cessText = it },
            label = { Text("Cess %") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(0.8f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Track Serial / IMEI Numbers", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = serialTracking, onCheckedChange = { serialTracking = it })
        }
      }

      if (categories.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          categories.filter { it.categoryType == "ITEM" }.forEach { cat ->
            FilterChip(
              selected = categoryId == cat.id,
              onClick = { categoryId = if (categoryId == cat.id) "" else cat.id },
              label = { Text(cat.name) },
            )
          }
        }
      }

      Button(
        onClick = {
          val saleP = GstCalculator.parseRupeesToPaise(saleRupees)
          val purchP = GstCalculator.parseRupeesToPaise(purchaseRupees)
          val stockM = GstCalculator.parseQtyToMilli(stockText)
          val alertM = GstCalculator.parseQtyToMilli(alertText)
          if (onSaveExtended != null) {
            onSaveExtended(
              name,
              itemType,
              sku,
              hsnSac,
              unit,
              saleP,
              purchP,
              taxBps,
              taxInclusive,
              stockM,
              alertM,
              categoryId,
              GstCalculator.parseRupeesToPaise(mrpRupees),
              GstCalculator.parseRupeesToPaise(wholesaleRupees),
              GstCalculator.parseQtyToMilli(wholesaleMinText),
              ((cessText.toDoubleOrNull() ?: 0.0) * 100).toInt().coerceIn(0, 10000),
              barcodeValue.ifBlank { sku },
              "",
              1000L,
              batchNo.trim(),
              serialTracking,
            )
          } else {
            onSave(name, itemType, sku, hsnSac, unit, saleP, purchP, taxBps, taxInclusive, stockM, alertM)
          }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_item_button"),
      ) {
        Text(if (existing == null) "Save Item" else "Update Item")
      }

      OutlinedButton(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Cancel")
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }

  if (showHsnDialog) {
    var hsnQuery by remember { mutableStateOf("") }
    val matches = remember(hsnQuery) { OfflineHsnCatalog.search(hsnQuery) }
    AlertDialog(
      onDismissRequest = { showHsnDialog = false },
      title = { Text("Offline HSN / SAC Lookup") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = hsnQuery,
            onValueChange = { hsnQuery = it },
            label = { Text("Search code or product") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(matches) { preset ->
              Row(
                modifier = Modifier.fillMaxWidth().clickable {
                  hsnSac = preset.code
                  taxBps = preset.defaultGstBps
                  if (name.isBlank()) name = preset.description.substringBefore("/").trim()
                  showHsnDialog = false
                }.padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("${preset.code} • ${preset.description}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(GstCalculator.formatTaxRate(preset.defaultGstBps), style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showHsnDialog = false }) { Text("Close") } },
    )
  }

  if (showItemBarcodeScanner) {
    BarcodeScannerSheet(
      title = "Scan Product Barcode",
      onDismiss = { showItemBarcodeScanner = false },
      onBarcodeDetected = { code ->
        barcodeValue = code
        if (sku.isBlank()) sku = code
        showItemBarcodeScanner = false
      },
    )
  }
}
