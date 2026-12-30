package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemBatchEntity
import com.example.data.local.ItemEntity
import com.example.data.local.ItemGodownStockEntity
import com.example.data.local.ItemSerialEntity
import com.example.data.local.ItemVariantEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.BusinessConfigCodec
import com.example.domain.GstCalculator
import com.example.ui.AppStrings
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.KarobarBottomSheetDialog
import com.example.ui.components.PartyAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tabbed Item Detail screen reproducing myBillBook's `ItemDetailFragment` + Variants (`SubItemUpsertFragment`):
 * stock timeline, multi-godown quantities, party-wise custom rates, serial/IMEI inventory, variants & direct editor.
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
  variants: List<ItemVariantEntity> = emptyList(),
  onSaveVariant: ((itemId: String, variantName: String, sku: String, barcode: String, salePaise: Long, purchPaise: Long, stockMilli: Long) -> Unit)? = null,
  onDeleteVariant: ((ItemVariantEntity) -> Unit)? = null,
  onEditVariant: ((existingId: String, itemId: String, variantName: String, sku: String, barcode: String, salePaise: Long, purchPaise: Long, stockMilli: Long) -> Unit)? = null,
  onAdjustStockWithGodown: ((ItemEntity, Long, String) -> Unit)? = null,
  onSaveItemFull: ((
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
    expiryMs: Long?,
    imageUri: String,
    purchaseTaxInclusive: Boolean,
  ) -> Unit)? = null,
  onCreateCategory: ((String) -> Unit)? = null,
  strings: AppStrings,
  canViewPurchasePrice: Boolean = true,
  templateItemFieldLabels: List<String> = emptyList(),
  onSaveItemWithCustomFields: ((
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
    expiryMs: Long?,
    imageUri: String,
    purchaseTaxInclusive: Boolean,
    customFieldsJson: String,
  ) -> Unit)? = null,
  batches: List<ItemBatchEntity> = emptyList(),
  onSaveBatch: ((itemId: String, batchNo: String, expiryMs: Long?, qtyMilli: Long, mrpPaise: Long, purchPaise: Long, salePaise: Long, existingId: String?) -> Unit)? = null,
  onDeleteBatch: ((ItemBatchEntity) -> Unit)? = null,
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((com.example.domain.GatedFeature) -> Unit)? = null,
) {
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
  var selectedTab by remember { mutableIntStateOf(0) }
  var showAdjustDialog by remember { mutableStateOf(false) }
  var showAddSerialDialog by remember { mutableStateOf(false) }
  var showAddVariantDialog by remember { mutableStateOf(false) }
  var showAddBatchDialog by remember { mutableStateOf(false) }
  var editingBatch by remember { mutableStateOf<ItemBatchEntity?>(null) }
  var editingVariant by remember { mutableStateOf<ItemVariantEntity?>(null) }
  var showEditSheet by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  if (item == null) {
    Scaffold(
      topBar = {
        TopAppBar(
          title = { Text(strings.itemDetailTitle) },
          navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) } },
        )
      }
    ) { pad ->
      Column(modifier = Modifier.padding(pad).padding(16.dp)) {
        EmptyLedgerCard(title = strings.itemNotFoundTitle, subtitle = strings.noItemsYet)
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
  val itemVariants = remember(variants, item.id) {
    variants.filter { it.itemId == item.id && !it.deleted }
  }
  val itemBatches = remember(batches, item.id) {
    batches.filter { it.itemId == item.id && !it.deleted }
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
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) }
        },
        actions = {
          IconButton(
            onClick = {
              if (onSaveItemFull != null) showEditSheet = true else onEditItem()
            },
            modifier = Modifier.testTag("edit_item_detail_btn"),
          ) {
            Icon(Icons.Filled.Edit, contentDescription = strings.editLabel)
          }
          IconButton(
            onClick = { showDeleteConfirm = true },
            modifier = Modifier.testTag("delete_item_detail_btn"),
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = strings.deleteLabel, tint = MaterialTheme.colorScheme.error)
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

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Sales Price", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text("${GstCalculator.formatInr(item.salePricePaise)} / ${item.unit}", style = TabularMoneyLarge, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
              if (canViewPurchasePrice) {
                Column(horizontalAlignment = Alignment.End) {
                  Text("Purchase Price", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                  Text(
                    if (item.purchasePricePaise > 0L) GstCalculator.formatInr(item.purchasePricePaise) else "Not set",
                    style = TabularMoneyMedium,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }

            if (item.itemType == "PRODUCT") {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(modifier = Modifier.weight(1f)) {
                  StatusPill(
                    text = "Current Stock: ${GstCalculator.formatQty(item.stockQtyMilli)} ${item.unit}",
                    containerColor = if (isLowStock) ledgerColors.payContainer else ledgerColors.collectContainer,
                    contentColor = if (isLowStock) ledgerColors.onPayContainer else ledgerColors.onCollectContainer,
                  )
                }
                OutlinedButton(
                  onClick = { showAdjustDialog = true },
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.testTag("open_adjust_stock_dialog_btn"),
                ) {
                  Icon(Icons.Filled.Inventory2, contentDescription = null)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(strings.adjustStockLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }

      item {
        val tabs = listOf(
          "Timeline (${itemMovements.size})",
          "Variants (${itemVariants.size})",
          "Batches (${itemBatches.size})",
          "Godowns (${itemGodowns.size})",
          "Party Rates (${customPrices.size})",
          "Serials (${serials.size})",
          "Info & Margin",
        )
        PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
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
          if (onSaveVariant != null) {
            item {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                  onClick = {
                    if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS, entitlement)) {
                      onRequestUpgrade?.invoke(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS)
                    } else {
                      showAddVariantDialog = true
                    }
                  },
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.testTag("add_item_variant_btn"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Add Variant / Sub-Item")
                }
              }
            }
          }
          if (itemVariants.isEmpty()) {
            item {
              EmptyLedgerCard(title = "No variants added", subtitle = "Add size, color, or pack variants (e.g. 500ml, Red XL) with separate pricing.")
            }
          } else {
            items(itemVariants, key = { it.id }) { v ->
              FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(v.variantName, style = MaterialTheme.typography.titleSmall)
                    Text(
                      "Sale ${GstCalculator.formatInr(v.salePricePaise)} • Stock ${GstCalculator.formatQty(v.stockQtyMilli)} ${item.unit}${if (v.sku.isNotBlank()) " • SKU ${v.sku}" else ""}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row {
                    if (onEditVariant != null) {
                      IconButton(
                        onClick = {
                          if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS, entitlement)) {
                            onRequestUpgrade?.invoke(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS)
                          } else {
                            editingVariant = v
                          }
                        },
                      ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Variant")
                      }
                    }
                    if (onDeleteVariant != null) {
                      IconButton(onClick = { onDeleteVariant(v) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Variant")
                      }
                    }
                  }
                }
              }
            }
          }
        }
        2 -> {
          if (onSaveBatch != null) {
            item {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                  onClick = {
                    if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS, entitlement)) {
                      onRequestUpgrade?.invoke(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS)
                    } else {
                      showAddBatchDialog = true
                    }
                  },
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.testTag("add_item_batch_btn"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(strings.addBatchLabel)
                }
              }
            }
          }
          if (itemBatches.isEmpty()) {
            item {
              EmptyLedgerCard(title = "No batches added", subtitle = "Track multiple batch numbers with independent expiry (FEFO) & stock.")
            }
          } else {
            items(itemBatches, key = { it.id }) { b ->
              val expText = b.expiryMs?.let { dateFmt.format(Date(it)).substringBefore(",") } ?: "No expiry"
              FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${b.batchNo} • $expText", style = MaterialTheme.typography.titleSmall)
                    Text(
                      "Qty ${GstCalculator.formatQty(b.qtyMilli)} ${item.unit} • Sale ${GstCalculator.formatInr(if (b.salePricePaise > 0L) b.salePricePaise else item.salePricePaise)} • MRP ${GstCalculator.formatInr(b.mrpPaise)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row {
                    if (onSaveBatch != null) {
                      IconButton(
                        onClick = {
                          if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS, entitlement)) {
                            onRequestUpgrade?.invoke(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS)
                          } else {
                            editingBatch = b
                          }
                        },
                      ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Batch")
                      }
                    }
                    if (onDeleteBatch != null) {
                      IconButton(onClick = { onDeleteBatch(b) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Batch")
                      }
                    }
                  }
                }
              }
            }
          }
        }
        3 -> {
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
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text(gName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                  Text("${GstCalculator.formatQty(gs.qtyMilli)} ${item.unit}", style = TabularMoneyMedium, maxLines = 1, softWrap = false)
                }
              }
            }
          }
        }
        4 -> {
          if (customPrices.isEmpty()) {
            item {
              EmptyLedgerCard(title = "No party-specific rates", subtitle = "Set special prices per party inside any Party Detail screen.")
            }
          } else {
            items(customPrices, key = { it.id }) { pip ->
              val pName = parties.firstOrNull { it.id == pip.partyId }?.name ?: "Party"
              FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text(pName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                  Text(GstCalculator.formatInr(pip.customPricePaise), style = TabularMoneyMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                }
              }
            }
          }
        }
        5 -> {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              OutlinedButton(
                onClick = {
                  if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS, entitlement)) {
                    onRequestUpgrade?.invoke(com.example.domain.GatedFeature.BATCH_SERIAL_VARIANTS)
                  } else {
                    showAddSerialDialog = true
                  }
                },
                shape = RoundedCornerShape(8.dp),
              ) {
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
        6 -> {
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
                val attrs = remember(item.customFieldsJson) { BusinessConfigCodec.parseLineColumnValues(item.customFieldsJson) }
                attrs.forEach { (k, v) -> InfoPair(k, v) }
              }
            }
          }
        }
      }
    }
  }

  if (showEditSheet && onSaveItemFull != null) {
    ItemEditorBottomSheet(
      existing = item,
      categories = categories,
      onDismiss = { showEditSheet = false },
      onDelete = {
        onDeleteItem(item)
        showEditSheet = false
        onBack()
      },
      onSave = { _, _, _, _, _, _, _, _, _, _, _ -> showEditSheet = false },
      onSaveFull = { name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive ->
        onSaveItemFull(item.id, name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive)
        showEditSheet = false
      },
      onCreateCategory = onCreateCategory,
      strings = strings,
      templateItemFieldLabels = templateItemFieldLabels,
      onSaveWithCustomFields = if (onSaveItemWithCustomFields != null) {
        { name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive, customJson ->
          onSaveItemWithCustomFields(item.id, name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive, customJson)
          showEditSheet = false
        }
      } else null,
    )
  }

  if (showAdjustDialog) {
    var qtyText by remember { mutableStateOf("1") }
    var isAddMode by remember { mutableStateOf(true) }
    var selectedAdjGodownId by remember(godowns) { mutableStateOf(godowns.firstOrNull()?.id ?: "") }
    AlertDialog(
      onDismissRequest = { showAdjustDialog = false },
      title = { Text("Adjust Stock • ${item.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { isAddMode = true }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Filled.Add, contentDescription = null)
              Text(if (isAddMode) "Add (+)" else "Add")
            }
            OutlinedButton(onClick = { isAddMode = false }, modifier = Modifier.weight(1f)) {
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
          if (godowns.isNotEmpty() && onAdjustStockWithGodown != null) {
            Text("Godown / Warehouse", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              godowns.forEach { g ->
                FlobizFilterChip(
                  selected = selectedAdjGodownId == g.id,
                  onClick = { selectedAdjGodownId = g.id },
                  label = g.name,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val qtyMilli = GstCalculator.parseQtyToMilli(qtyText)
            if (qtyMilli > 0L) {
              val delta = if (isAddMode) qtyMilli else -qtyMilli
              if (onAdjustStockWithGodown != null) {
                onAdjustStockWithGodown(item, delta, selectedAdjGodownId)
              } else {
                onAdjustStock(item, delta)
              }
              showAdjustDialog = false
            }
          },
          modifier = Modifier.testTag("confirm_adjust_stock_btn"),
        ) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showAdjustDialog = false }) { Text(strings.cancelLabel) } },
    )
  }

  if ((showAddVariantDialog || editingVariant != null) && (onSaveVariant != null || onEditVariant != null)) {
    val targetVar = editingVariant
    var vName by remember(targetVar) { mutableStateOf(targetVar?.variantName ?: "") }
    var vSku by remember(targetVar) { mutableStateOf(targetVar?.sku ?: "") }
    var vSale by remember(targetVar) { mutableStateOf(GstCalculator.paiseToPlainRupees(targetVar?.salePricePaise ?: item.salePricePaise)) }
    var vPurch by remember(targetVar) { mutableStateOf(GstCalculator.paiseToPlainRupees(targetVar?.purchasePricePaise ?: item.purchasePricePaise)) }
    var vStock by remember(targetVar) { mutableStateOf(GstCalculator.formatQty(targetVar?.stockQtyMilli ?: 0L)) }
    AlertDialog(
      onDismissRequest = { showAddVariantDialog = false; editingVariant = null },
      title = { Text(if (targetVar == null) "Add Variant for ${item.name}" else "Edit Variant • ${targetVar.variantName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = vName, onValueChange = { vName = it }, label = { Text("Variant Name (e.g. Red / XL / 500ml) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = vSku, onValueChange = { vSku = it }, label = { Text("Variant SKU (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = vSale, onValueChange = { vSale = it }, label = { Text("Sale Price (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = vPurch, onValueChange = { vPurch = it }, label = { Text("Purchase Price (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = vStock, onValueChange = { vStock = it }, label = { Text("Variant Stock (${item.unit})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(onClick = {
          if (vName.isNotBlank()) {
            val sP = GstCalculator.parseRupeesToPaise(vSale)
            val pP = GstCalculator.parseRupeesToPaise(vPurch)
            val stk = GstCalculator.parseQtyToMilli(vStock)
            if (targetVar != null && onEditVariant != null) {
              onEditVariant(targetVar.id, item.id, vName, vSku, targetVar.barcodeValue, sP, pP, stk)
            } else {
              onSaveVariant?.invoke(item.id, vName, vSku, "", sP, pP, stk)
            }
            showAddVariantDialog = false
            editingVariant = null
          }
        }) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showAddVariantDialog = false; editingVariant = null }) { Text(strings.cancelLabel) } },
    )
  }

  if (showAddSerialDialog) {
    var serialNo by remember { mutableStateOf("") }
    KarobarBottomSheetDialog(
      title = "Add Serial / IMEI",
      onDismissRequest = { showAddSerialDialog = false },
    ) {
      OutlinedTextField(
        value = serialNo,
        onValueChange = { serialNo = it },
        label = { Text("Serial / IMEI Number") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
          if (serialNo.isNotBlank()) {
            onAddSerial(item.id, serialNo)
            showAddSerialDialog = false
          }
        }),
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = { showAddSerialDialog = false },
          modifier = Modifier.weight(1f),
        ) { Text(strings.cancelLabel) }
        Button(
          onClick = {
            if (serialNo.isNotBlank()) {
              onAddSerial(item.id, serialNo)
              showAddSerialDialog = false
            }
          },
          modifier = Modifier.weight(1f),
        ) { Text(strings.saveLabel) }
      }
    }
  }

  if (showDeleteConfirm) {
    KarobarBottomSheetDialog(
      title = "Delete Item?",
      onDismissRequest = { showDeleteConfirm = false },
    ) {
      Text(
        "Remove \"${item.name}\" from active catalogue? Past invoices remain unchanged.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.padding(top = 4.dp))
      OutlinedButton(
        onClick = { showDeleteConfirm = false },
        modifier = Modifier.fillMaxWidth(),
      ) { Text(strings.cancelLabel) }
      Button(
        onClick = {
          showDeleteConfirm = false
          onDeleteItem(item)
          onBack()
        },
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
        modifier = Modifier.fillMaxWidth().testTag("confirm_delete_item_btn"),
      ) { Text(strings.deleteLabel) }
    }
  }

  if ((showAddBatchDialog || editingBatch != null) && onSaveBatch != null) {
    val targetB = editingBatch
    var bNo by remember(targetB) { mutableStateOf(targetB?.batchNo ?: "") }
    var bQty by remember(targetB) { mutableStateOf(GstCalculator.formatQty(targetB?.qtyMilli ?: 0L)) }
    var bSale by remember(targetB) { mutableStateOf(GstCalculator.paiseToPlainRupees(targetB?.salePricePaise ?: item.salePricePaise)) }
    var bMrp by remember(targetB) { mutableStateOf(GstCalculator.paiseToPlainRupees(targetB?.mrpPaise ?: item.mrpPaise)) }
    var bExpDays by remember(targetB) {
      mutableStateOf(
        targetB?.expiryMs?.let { (((it - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L)).toString() } ?: ""
      )
    }
    AlertDialog(
      onDismissRequest = { showAddBatchDialog = false; editingBatch = null },
      title = { Text(if (targetB == null) "${strings.addBatchLabel} • ${item.name}" else "Edit Batch • ${targetB.batchNo}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = bNo, onValueChange = { bNo = it }, label = { Text("Batch / Lot # *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("batch_no_input"))
          OutlinedTextField(value = bQty, onValueChange = { bQty = it }, label = { Text("Batch Qty (${item.unit})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = bSale, onValueChange = { bSale = it }, label = { Text("Sale Price (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = bMrp, onValueChange = { bMrp = it }, label = { Text("MRP (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(
            value = bExpDays,
            onValueChange = { bExpDays = it.filter { c -> c.isDigit() } },
            label = { Text("Expires in Days (Optional)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (bNo.isNotBlank()) {
              val expMs = bExpDays.toLongOrNull()?.let { System.currentTimeMillis() + it * 86_400_000L }
              onSaveBatch(
                item.id,
                bNo.trim(),
                expMs,
                GstCalculator.parseQtyToMilli(bQty),
                GstCalculator.parseRupeesToPaise(bMrp),
                targetB?.purchasePricePaise ?: item.purchasePricePaise,
                GstCalculator.parseRupeesToPaise(bSale),
                targetB?.id,
              )
              showAddBatchDialog = false
              editingBatch = null
            }
          },
          modifier = Modifier.testTag("save_item_batch_btn"),
        ) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showAddBatchDialog = false; editingBatch = null }) { Text(strings.cancelLabel) } },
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
