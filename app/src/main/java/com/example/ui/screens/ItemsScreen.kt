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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.local.ItemEntity
import com.example.domain.GstCalculator
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyMedium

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
) {
  val ledgerColors = LocalLedgerColors.current
  var query by remember { mutableStateOf("") }
  var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
  var editingItem by remember { mutableStateOf<ItemEntity?>(null) }
  var showEditor by remember(openAddSheetInitially) { mutableStateOf(openAddSheetInitially) }

  val filtered =
    remember(items, query, filter) {
      items.filter { item ->
        val matchesQuery =
          query.isBlank() ||
            item.name.contains(query, ignoreCase = true) ||
            item.hsnSac.contains(query, ignoreCase = true) ||
            item.sku.contains(query, ignoreCase = true)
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

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search item name, HSN/SAC, or SKU") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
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
                editingItem = item
                showEditor = true
              }
              .testTag("item_card_${item.name}"),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  StatusPill(
                    text = "GST ${item.taxRateBps / 100}%",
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
  ) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var itemType by remember(existing) { mutableStateOf(existing?.itemType ?: "PRODUCT") }
  var hsnSac by remember(existing) { mutableStateOf(existing?.hsnSac ?: "") }
  var sku by remember(existing) { mutableStateOf(existing?.sku ?: "") }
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
  var taxBps by remember(existing) { mutableIntStateOf(existing?.taxRateBps ?: 1800) }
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

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = hsnSac,
          onValueChange = { hsnSac = it.take(12) },
          label = { Text(if (itemType == "SERVICE") "SAC Code" else "HSN Code") },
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

      Text("GST Rate Slab", style = MaterialTheme.typography.labelLarge)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        GstCalculator.gstSlabsBps.forEach { slab ->
          FilterChip(
            selected = taxBps == slab,
            onClick = { taxBps = slab },
            label = { Text("${slab / 100}%") },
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

      OutlinedTextField(
        value = sku,
        onValueChange = { sku = it.take(40) },
        label = { Text("SKU / Barcode (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Button(
        onClick = {
          onSave(
            name,
            itemType,
            sku,
            hsnSac,
            unit,
            GstCalculator.parseRupeesToPaise(saleRupees),
            GstCalculator.parseRupeesToPaise(purchaseRupees),
            taxBps,
            taxInclusive,
            GstCalculator.parseQtyToMilli(stockText),
            GstCalculator.parseQtyToMilli(alertText),
          )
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
}
