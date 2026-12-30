package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.BusinessEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ItemEntity
import com.example.data.local.ItemSerialEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.AppUnits
import com.example.domain.BusinessConfigCodec
import com.example.domain.GstCalculator
import com.example.domain.OfflineHsnCatalog
import com.example.domain.OfflineProductLibrary
import com.example.domain.StarterProductTemplate
import com.example.pdf.BarcodeLabelGenerator
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.BackToTopButton
import com.example.ui.components.BottomSearchAndFilterDock
import com.example.ui.components.CropPreset
import com.example.ui.components.DualFloatingActionBar
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.FullRowToggleItem
import com.example.ui.components.ImageCropperDialog
import com.example.ui.components.KarobarBottomSheetDialog
import com.example.ui.components.PartyAvatarBadge
import com.example.ui.components.StatusPill
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyMedium
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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
  itemSerials: List<ItemSerialEntity> = emptyList(),
  onCreateCategory: ((String) -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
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
  onBulkUpdateItems: ((itemIds: List<String>, taxRateBps: Int?, pricePctDelta: Double?) -> Unit)? = null,
  onOpenItemDetail: ((String) -> Unit)? = null,
  onImportStarterTemplates: ((List<StarterProductTemplate>) -> Unit)? = null,
  canViewPurchasePrice: Boolean = true,
  showPurchasePricePref: Boolean = true,
  showGstBadgePref: Boolean = true,
  defaultLowStockMilli: Long = 5000L,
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
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((com.example.domain.GatedFeature) -> Unit)? = null,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  var query by remember { mutableStateOf("") }
  var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
  var categoryFilter by remember { mutableStateOf("ALL") }
  var sortOrder by remember { mutableStateOf("NAME_ASC") }
  var showSortSheet by remember { mutableStateOf(false) }
  var showStarterLibrarySheet by remember { mutableStateOf(false) }
  var quickAdjustTarget by remember { mutableStateOf<ItemEntity?>(null) }
  var editingItem by remember { mutableStateOf<ItemEntity?>(null) }
  var showEditor by remember(openAddSheetInitially) { mutableStateOf(openAddSheetInitially) }
  var showSearchBarcode by remember { mutableStateOf(false) }
  var bulkMode by remember { mutableStateOf(false) }
  val selectedBulkIds = remember { mutableStateListOf<String>() }
  var showBulkGstDialog by remember { mutableStateOf(false) }
  var showStickerSheetDialog by remember { mutableStateOf(false) }
  var historyItem by remember { mutableStateOf<ItemEntity?>(null) }
  var serialViewerItem by remember { mutableStateOf<ItemEntity?>(null) }
  val nowMs = remember { System.currentTimeMillis() }
  val expiryDf = remember { SimpleDateFormat("dd MMM yy", Locale.ENGLISH) }

  val csvPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (!text.isNullOrBlank()) onImportItemsCsv(text)
      }
    }

  val itemCategories = remember(categories) {
    categories.filter { !it.deleted && it.categoryType == "ITEM" }
  }
  val filtered =
    remember(items, query, filter, categoryFilter, sortOrder) {
      val list = items.filter { item ->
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
            "EXPIRING" ->
              item.expiryMs != null && item.expiryMs <= (nowMs + 30L * 86_400_000L)
            else -> true
          }
        val matchesCat = categoryFilter == "ALL" || item.categoryId == categoryFilter
        matchesQuery && matchesType && matchesCat
      }
      when (sortOrder) {
        "STOCK_LOW" -> list.sortedBy { it.stockQtyMilli }
        "PRICE_HIGH" -> list.sortedByDescending { it.salePricePaise }
        else -> list.sortedBy { it.name.lowercase() }
      }
    }

  val listState = rememberLazyListState()
  val activeFilterCount =
    (if (filter != "ALL") 1 else 0) +
      (if (categoryFilter != "ALL") 1 else 0) +
      (if (sortOrder != "NAME_ASC") 1 else 0)

  Box(modifier = Modifier.fillMaxSize()) {
  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding() + 12.dp,
        bottom = contentPadding.calculateBottomPadding() + 168.dp,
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
          Text(strings.itemsTitle, style = MaterialTheme.typography.headlineSmall)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (onImportStarterTemplates != null) {
              IconButton(
                onClick = { showStarterLibrarySheet = true },
                modifier = Modifier.testTag("open_starter_library_btn"),
              ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = "Starter Product Library")
              }
            }
            IconButton(
              onClick = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.STICKER_SHEETS, entitlement)) {
                  onRequestUpgrade?.invoke(com.example.domain.GatedFeature.STICKER_SHEETS)
                  return@IconButton
                }
                if (business != null && filtered.isNotEmpty()) {
                  showStickerSheetDialog = true
                } else {
                  onShowMessage("Add items first to print barcode labels")
                }
              },
              modifier = Modifier.testTag("open_batch_sticker_sheet_btn"),
            ) {
              Icon(Icons.Filled.Print, contentDescription = "Batch Barcode Sticker Sheet")
            }
            IconButton(onClick = { csvPicker.launch("text/*") }) {
              Icon(Icons.Filled.UploadFile, contentDescription = "Import Items CSV")
            }
          }
        }

        if (bulkMode) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "${selectedBulkIds.size} selected",
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = { showBulkGstDialog = true },
              enabled = selectedBulkIds.isNotEmpty(),
              modifier = Modifier.testTag("open_bulk_update_dialog_btn"),
            ) { Text("Bulk Update GST / Price", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
          }
        }

        if (activeFilterCount > 0) {
          Text(
            "$activeFilterCount filter(s) active • ${filtered.size} shown",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    if (filtered.isEmpty()) {
      val hasActiveFilters = query.isNotBlank() || filter != "ALL" || categoryFilter != "ALL"
      item {
        EmptyLedgerCard(
          title = if (items.isEmpty()) strings.noItemsYet else "No matching items",
          subtitle =
            if (items.isNotEmpty() && hasActiveFilters) "No items match your current search or filter chips."
            else "Add products or services with HSN/SAC codes and GST slabs for 1-tap billing.",
          actionLabel = if (items.isNotEmpty() && hasActiveFilters) "Clear Filters" else strings.addItem,
          onAction = {
            if (items.isNotEmpty() && hasActiveFilters) {
              query = ""
              filter = "ALL"
              categoryFilter = "ALL"
            } else {
              editingItem = null
              showEditor = true
            }
          },
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }
    } else {
      items(filtered, key = { it.id }) { item ->
        val isLowStock = item.itemType == "PRODUCT" && item.stockQtyMilli <= item.lowStockAlertMilli
        val isExpired = item.expiryMs != null && item.expiryMs < nowMs
        val isExpiringSoon = item.expiryMs != null && !isExpired && item.expiryMs <= (nowMs + 30L * 86_400_000L)
        FlobizSectionCard(
          cornerRadius = 10.dp,
          onClick = {
            if (bulkMode) {
              if (selectedBulkIds.contains(item.id)) selectedBulkIds.remove(item.id) else selectedBulkIds.add(item.id)
            } else if (onOpenItemDetail != null) {
              onOpenItemDetail(item.id)
            } else {
              editingItem = item
              showEditor = true
            }
          },
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("item_card_${item.name}"),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              if (bulkMode) {
                Checkbox(
                  checked = selectedBulkIds.contains(item.id),
                  onCheckedChange = { c -> if (c) selectedBulkIds.add(item.id) else selectedBulkIds.remove(item.id) },
                )
              }
              if (item.imageUri.isNotBlank()) {
                AsyncImage(
                  model = if (item.imageUri.startsWith("/")) File(item.imageUri) else item.imageUri,
                  contentDescription = item.name,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.padding(end = 10.dp)
                      .size(40.dp)
                      .clip(RoundedCornerShape(8.dp)),
                )
              } else {
                PartyAvatarBadge(name = item.name, size = 32.dp)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                  modifier = Modifier.horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  if (showGstBadgePref) {
                    StatusPill(
                      text = "GST ${GstCalculator.formatTaxRate(item.taxRateBps)}",
                      containerColor = ledgerColors.gstContainer,
                      contentColor = ledgerColors.onGstContainer,
                    )
                  }
                  if (item.hsnSac.isNotBlank()) {
                    StatusPill(
                      text = "HSN ${item.hsnSac}",
                      containerColor = MaterialTheme.colorScheme.surfaceVariant,
                      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  val itemExpiryMs = item.expiryMs
                  if (isExpired && itemExpiryMs != null) {
                    StatusPill(
                      text = "Expired ${expiryDf.format(Date(itemExpiryMs))}",
                      containerColor = MaterialTheme.colorScheme.errorContainer,
                      contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                  } else if (isExpiringSoon && itemExpiryMs != null) {
                    StatusPill(
                      text = "Exp ${expiryDf.format(Date(itemExpiryMs))}",
                      containerColor = ledgerColors.payContainer,
                      contentColor = ledgerColors.onPayContainer,
                    )
                  }
                }
              }

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = GstCalculator.formatInr(item.salePricePaise),
                  style = TabularMoneyMedium,
                  maxLines = 1,
                  softWrap = false,
                )
                Text(
                  text = if (canViewPurchasePrice && showPurchasePricePref && item.purchasePricePaise > 0L) "Buy: ${GstCalculator.formatInr(item.purchasePricePaise)}" else "per ${item.unit}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }

            if (item.itemType == "PRODUCT") {
              Spacer(modifier = Modifier.height(8.dp))
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                StatusPill(
                  text = "Stock: ${GstCalculator.formatQty(item.stockQtyMilli)} ${item.unit}",
                  containerColor =
                    if (isLowStock) ledgerColors.payContainer else ledgerColors.collectContainer,
                  contentColor =
                    if (isLowStock) ledgerColors.onPayContainer else ledgerColors.onCollectContainer,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  val itemSerialCount = itemSerials.count { it.itemId == item.id && it.status == "IN_STOCK" }
                  if (item.serialTracking || itemSerials.any { it.itemId == item.id }) {
                    IconButton(
                      onClick = { serialViewerItem = item },
                      modifier = Modifier.testTag("serial_stock_btn_${item.name}"),
                    ) {
                      Icon(Icons.Filled.ConfirmationNumber, contentDescription = "${strings.serialNumbers} ($itemSerialCount)")
                    }
                  }
                  IconButton(onClick = { quickAdjustTarget = item }, modifier = Modifier.testTag("quick_adjust_btn_${item.name}")) {
                    Icon(Icons.Filled.Edit, contentDescription = "Custom Adjust Stock")
                  }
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

  Column(
    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
      BackToTopButton(
        listState = listState,
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp, bottom = 6.dp),
      )
    }
    DualFloatingActionBar(
      secondaryLabel = if (bulkMode) "Exit Bulk (${selectedBulkIds.size})" else "Bulk Action",
      secondaryIcon = Icons.Filled.Checklist,
      onSecondaryClick = {
        bulkMode = !bulkMode
        if (!bulkMode) selectedBulkIds.clear()
      },
      primaryLabel = strings.addItem,
      primaryIcon = Icons.Filled.Add,
      onPrimaryClick = {
        editingItem = null
        showEditor = true
      },
      secondaryTestTag = "toggle_bulk_items_btn",
      primaryTestTag = "add_item_fab",
      modifier = Modifier.padding(bottom = 8.dp),
    )
    BottomSearchAndFilterDock(
      query = query,
      onQueryChange = { query = it },
      placeholder = strings.searchItemsHint,
      searchTestTag = "search_items_input",
      trailingIcon = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (query.isNotBlank()) {
            IconButton(onClick = { query = "" }, modifier = Modifier.testTag("clear_items_search_btn")) {
              Icon(Icons.Filled.Close, contentDescription = "Clear search")
            }
          }
          IconButton(onClick = { showSearchBarcode = true }) {
            Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan Barcode")
          }
        }
      },
      activeFilterCount = activeFilterCount,
      onFilterClick = { showSortSheet = true },
      filterTestTag = "items_filter_btn",
      filterContentDescription = "Filter and sort items",
      bottomPadding = contentPadding.calculateBottomPadding(),
    )
  }
  }

  if (showStarterLibrarySheet && onImportStarterTemplates != null) {
    var selectedIndustry by remember { mutableStateOf(OfflineProductLibrary.industries.first()) }
    val industryItems = remember(selectedIndustry) { OfflineProductLibrary.forIndustry(selectedIndustry) }
    val picked = remember(selectedIndustry) { mutableStateListOf<String>().apply { addAll(industryItems.map { it.name }) } }
    ModalBottomSheet(
      onDismissRequest = { showStarterLibrarySheet = false },
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
      Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Starter Product Library (Offline)", style = MaterialTheme.typography.titleLarge)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OfflineProductLibrary.industries.forEach { ind ->
            FlobizFilterChip(selected = selectedIndustry == ind, onClick = { selectedIndustry = ind }, label = ind)
          }
        }
        LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          items(industryItems, key = { it.name }) { tmpl ->
            val checked = picked.contains(tmpl.name)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable {
                  if (checked) picked.remove(tmpl.name) else picked.add(tmpl.name)
                },
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(checked = checked, onCheckedChange = {
                if (it) { if (!picked.contains(tmpl.name)) picked.add(tmpl.name) } else picked.remove(tmpl.name)
              })
              Column(modifier = Modifier.weight(1f)) {
                Text(tmpl.name, style = MaterialTheme.typography.titleSmall)
                Text("HSN ${tmpl.hsnSac} • GST ${GstCalculator.formatTaxRate(tmpl.taxRateBps)} • ${GstCalculator.formatInr(tmpl.salePricePaise)}/${tmpl.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
        Button(
          onClick = {
            onImportStarterTemplates(industryItems.filter { picked.contains(it.name) })
            showStarterLibrarySheet = false
          },
          enabled = picked.isNotEmpty(),
          modifier = Modifier.fillMaxWidth().testTag("confirm_import_starter_library_btn"),
        ) { Text("Add ${picked.size} Selected ${if (picked.size == 1) "Item" else "Items"}") }
        Spacer(modifier = Modifier.height(14.dp))
      }
    }
  }

  if (showSortSheet) {
    KarobarBottomSheetDialog(
      title = "Filter & Sort Items",
      onDismissRequest = { showSortSheet = false },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Stock & Item Type", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            "ALL" to strings.allLabel,
            "LOW_STOCK" to strings.lowStockLabel,
            "PRODUCT" to strings.productsLabel,
            "SERVICE" to strings.servicesLabel,
            "EXPIRING" to "Expiring Soon",
          ).forEach { (key, label) ->
            FlobizFilterChip(
              selected = filter == key,
              onClick = { filter = key },
              label = label,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
        if (itemCategories.isNotEmpty()) {
          Text("Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FlobizFilterChip(selected = categoryFilter == "ALL", onClick = { categoryFilter = "ALL" }, label = "All Categories")
            itemCategories.forEach { cat ->
              FlobizFilterChip(selected = categoryFilter == cat.id, onClick = { categoryFilter = cat.id }, label = cat.name)
            }
          }
        }
        Text("Sort Order", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            "NAME_ASC" to "Name (A to Z)",
            "STOCK_LOW" to "Lowest Stock First",
            "PRICE_HIGH" to "Highest Sale Price First",
          ).forEach { (key, label) ->
            FlobizFilterChip(
              selected = sortOrder == key,
              onClick = { sortOrder = key; showSortSheet = false },
              label = label,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = {
            filter = "ALL"
            categoryFilter = "ALL"
            sortOrder = "NAME_ASC"
            showSortSheet = false
          },
          modifier = Modifier.weight(1f),
        ) { Text("Reset") }
        Button(
          onClick = { showSortSheet = false },
          modifier = Modifier.weight(1f),
        ) { Text("Apply (${filtered.size})") }
      }
    }
  }

  quickAdjustTarget?.let { target ->
    var deltaQty by remember { mutableStateOf("1") }
    var isAdd by remember { mutableStateOf(true) }
    KarobarBottomSheetDialog(
      title = "Adjust Stock • ${target.name}",
      onDismissRequest = { quickAdjustTarget = null },
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FlobizFilterChip(selected = isAdd, onClick = { isAdd = true }, label = "Add (+)")
        FlobizFilterChip(selected = !isAdd, onClick = { isAdd = false }, label = "Reduce (-)")
      }
      OutlinedTextField(
        value = deltaQty,
        onValueChange = { deltaQty = it },
        label = { Text("Quantity (${target.unit})") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
          val qtyMilli = GstCalculator.parseQtyToMilli(deltaQty)
          if (qtyMilli > 0L) {
            onAdjustStock(target, if (isAdd) qtyMilli else -qtyMilli)
            quickAdjustTarget = null
          }
        }),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = { quickAdjustTarget = null },
          modifier = Modifier.weight(1f),
        ) { Text("Cancel") }
        Button(
          onClick = {
            val qtyMilli = GstCalculator.parseQtyToMilli(deltaQty)
            if (qtyMilli > 0L) {
              onAdjustStock(target, if (isAdd) qtyMilli else -qtyMilli)
              quickAdjustTarget = null
            }
          },
          modifier = Modifier.weight(1f),
        ) { Text("Apply") }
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
      onSaveFull = if (onSaveItemFull != null) {
        { name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive ->
          onSaveItemFull(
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
            expiryMs,
            imageUri,
            purchInclusive,
          )
          showEditor = false
          editingItem = null
          onConsumeInitialFlags()
        }
      } else null,
      onCreateCategory = onCreateCategory,
      strings = strings,
      defaultLowStockMilli = defaultLowStockMilli,
      templateItemFieldLabels = templateItemFieldLabels,
      onSaveWithCustomFields = if (onSaveItemWithCustomFields != null) {
        { name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive, customJson ->
          onSaveItemWithCustomFields(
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
            expiryMs,
            imageUri,
            purchInclusive,
            customJson,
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
    var applyGst by remember { mutableStateOf(true) }
    var chosenBps by remember { mutableIntStateOf(1800) }
    var pctText by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showBulkGstDialog = false },
      title = { Text("Bulk Update (${selectedBulkIds.size} items)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Change GST Rate Slab", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = applyGst, onCheckedChange = { applyGst = it })
          }
          if (applyGst) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              GstCalculator.gstSlabsBps.forEach { slab ->
                FilterChip(selected = chosenBps == slab, onClick = { chosenBps = slab }, label = { Text(GstCalculator.formatTaxRate(slab)) })
              }
            }
          }
          OutlinedTextField(
            value = pctText,
            onValueChange = { pctText = it },
            label = { Text("Sale Price Adjustment % (e.g. 5 or -10)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("bulk_price_pct_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val pct = pctText.trim().toDoubleOrNull()
            val gstOrNull = if (applyGst) chosenBps else null
            if (onBulkUpdateItems != null) {
              onBulkUpdateItems(selectedBulkIds.toList(), gstOrNull, pct)
            } else if (applyGst) {
              onBulkUpdateGst(selectedBulkIds.toList(), chosenBps)
            }
            selectedBulkIds.clear()
            bulkMode = false
            showBulkGstDialog = false
          },
          modifier = Modifier.testTag("confirm_bulk_update_btn"),
        ) { Text("Apply") }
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

  serialViewerItem?.let { item ->
    val serials = remember(itemSerials, item.id) { itemSerials.filter { it.itemId == item.id } }
    val inStock = serials.filter { it.status == "IN_STOCK" }
    val sold = serials.filter { it.status != "IN_STOCK" }
    AlertDialog(
      onDismissRequest = { serialViewerItem = null },
      title = { Text("${strings.serialNumbers} • ${item.name}") },
      text = {
        LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          if (serials.isEmpty()) {
            item { Text("No serial/IMEI numbers recorded yet. Purchase or sell this item with serial numbers to populate stock.") }
          } else {
            item {
              Text(
                "In Stock (${inStock.size}) • Sold/Out (${sold.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            items(serials, key = { it.id }) { sn ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(sn.serialNo, style = MaterialTheme.typography.bodyMedium)
                StatusPill(
                  text = sn.status,
                  containerColor =
                    if (sn.status == "IN_STOCK") ledgerColors.collectContainer else MaterialTheme.colorScheme.surfaceVariant,
                  contentColor =
                    if (sn.status == "IN_STOCK") ledgerColors.onCollectContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { serialViewerItem = null }) { Text("Close") } },
    )
  }

  if (showStickerSheetDialog && business != null) {
    val labelQtyMap =
      remember(filtered) {
        mutableStateMapOf<String, Int>().apply {
          filtered.forEach { this[it.id] = 1 }
        }
      }
    var gridPreset by remember { mutableStateOf("3x7") }
    AlertDialog(
      onDismissRequest = { showStickerSheetDialog = false },
      title = { Text("Batch Barcode Sticker Sheet") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Choose A4 sticker grid & label copies per item:", style = MaterialTheme.typography.bodySmall)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = gridPreset == "3x7",
              onClick = { gridPreset = "3x7" },
              label = { Text("3×7 Stickers (21/pg)") },
              modifier = Modifier.testTag("sticker_grid_3x7"),
            )
            FilterChip(
              selected = gridPreset == "4x8",
              onClick = { gridPreset = "4x8" },
              label = { Text("4×8 Compact (32/pg)") },
              modifier = Modifier.testTag("sticker_grid_4x8"),
            )
          }
          LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(filtered, key = { it.id }) { itm ->
              val q = labelQtyMap[itm.id] ?: 0
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(itm.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("MRP ${GstCalculator.formatInr(if (itm.mrpPaise > 0L) itm.mrpPaise else itm.salePricePaise)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  IconButton(onClick = { labelQtyMap[itm.id] = (q - 1).coerceAtLeast(0) }) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease ${itm.name}")
                  }
                  Text("$q", style = MaterialTheme.typography.titleSmall)
                  IconButton(onClick = { labelQtyMap[itm.id] = (q + 1).coerceAtMost(100) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase ${itm.name}")
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val pairs = filtered.mapNotNull { itm ->
              val q = labelQtyMap[itm.id] ?: 0
              if (q > 0) itm to q else null
            }
            if (pairs.isEmpty()) {
              onShowMessage("Set at least 1 label copy")
            } else {
              val (cols, rows) = if (gridPreset == "3x7") 3 to 7 else 4 to 8
              val res = BarcodeLabelGenerator.generateAndShareBatchStickerSheetPdf(context, business, pairs, cols, rows)
              if (res.isFailure) onShowMessage("Sticker PDF error: ${res.exceptionOrNull()?.message}")
              showStickerSheetDialog = false
            }
          },
          modifier = Modifier.testTag("generate_batch_stickers_btn"),
        ) { Text("Generate PDF") }
      },
      dismissButton = { TextButton(onClick = { showStickerSheetDialog = false }) { Text(strings.cancelLabel) } },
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
  onCreateCategory: ((String) -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
  defaultLowStockMilli: Long = 5000L,
  templateItemFieldLabels: List<String> = emptyList(),
  onSaveWithCustomFields: ((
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
  onSaveFull: ((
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
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val nextFocusActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
  val doneFocusActions = KeyboardActions(onDone = { focusManager.clearFocus() })
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showCreateCatDialog by remember { mutableStateOf(false) }
  var showDiscardConfirm by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var showExpiryPicker by remember { mutableStateOf(false) }
  var nameError by remember { mutableStateOf<String?>(null) }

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
  var purchaseTaxInclusive by remember(existing) { mutableStateOf(existing?.purchaseTaxInclusive ?: false) }
  var stockText by remember(existing) {
    mutableStateOf(
      existing?.stockQtyMilli?.let { GstCalculator.formatQty(it) } ?: "0"
    )
  }
  var alertText by remember(existing, defaultLowStockMilli) {
    mutableStateOf(
      existing?.lowStockAlertMilli?.let { GstCalculator.formatQty(it) } ?: GstCalculator.formatQty(defaultLowStockMilli)
    )
  }
  var categoryId by remember(existing) { mutableStateOf(existing?.categoryId ?: "") }
  var altUnit by remember(existing) { mutableStateOf(existing?.altUnit ?: "") }
  var altConvText by remember(existing) {
    mutableStateOf(
      existing?.takeIf { it.altUnit.isNotBlank() && it.altUnitConversionMilli > 0L }
        ?.let { GstCalculator.formatQty(it.altUnitConversionMilli) } ?: ""
    )
  }
  var batchNo by remember(existing) { mutableStateOf(existing?.batchNo ?: "") }
  var serialTracking by remember(existing) { mutableStateOf(existing?.serialTracking ?: false) }
  var expiryMs by remember(existing) { mutableStateOf(existing?.expiryMs) }
  var imageUri by remember(existing) { mutableStateOf(existing?.imageUri ?: "") }
  var showHsnDialog by remember { mutableStateOf(false) }
  var showItemBarcodeScanner by remember { mutableStateOf(false) }
  val itemCustomFields = remember(existing) {
    androidx.compose.runtime.mutableStateMapOf<String, String>().apply {
      putAll(BusinessConfigCodec.parseLineColumnValues(existing?.customFieldsJson.orEmpty()))
    }
  }
  var newAttrKey by remember { mutableStateOf("") }
  var newAttrVal by remember { mutableStateOf("") }

  val isDirty =
    name != (existing?.name ?: "") ||
      saleRupees != (existing?.salePricePaise?.let { GstCalculator.paiseToPlainRupees(it) } ?: "") ||
      imageUri != (existing?.imageUri ?: "") ||
      expiryMs != existing?.expiryMs

  var pendingItemCropUri by remember { mutableStateOf<Uri?>(null) }
  var imageError by remember { mutableStateOf<String?>(null) }

  val imagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null) {
        imageError = null
        pendingItemCropUri = uri
      }
    }

  pendingItemCropUri?.let { uri ->
    ImageCropperDialog(
      title = "Crop Item Photo",
      sourceUri = uri,
      filePrefix = "item_${existing?.id ?: "new"}",
      defaultPreset = CropPreset.LOGO,
      outputMaxWidthPx = 800,
      onReplaceImage = {
        pendingItemCropUri = null
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onDismiss = { pendingItemCropUri = null },
      onCroppedSaved = { path ->
        imageUri = path
        imageError = null
        pendingItemCropUri = null
      },
      onError = { msg ->
        imageError = msg
        pendingItemCropUri = null
      },
    )
  }

  BackHandler(enabled = true) {
    if (isDirty) showDiscardConfirm = true else onDismiss()
  }

  ModalBottomSheet(onDismissRequest = {
    if (isDirty) showDiscardConfirm = true else onDismiss()
  }, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        if (existing == null) "Add Item" else "Edit Item",
        style = MaterialTheme.typography.headlineSmall,
      )

      // Item Photo Picker (Zero-Permission Photo Picker + Coil)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (imageUri.isNotBlank()) {
          AsyncImage(
            model = if (imageUri.startsWith("/")) File(imageUri) else imageUri,
            contentDescription = "Item Thumbnail",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
          )
        }
        OutlinedButton(
          onClick = {
            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          modifier = Modifier.weight(1f).testTag("pick_item_image_btn"),
        ) {
          Icon(Icons.Filled.Image, contentDescription = null)
          Spacer(modifier = Modifier.padding(horizontal = 4.dp))
          Text(if (imageUri.isBlank()) "Add Item Photo" else "Change Photo")
        }
        if (imageUri.isNotBlank()) {
          TextButton(onClick = { imageUri = ""; imageError = null }) { Text("Remove") }
        }
      }
      imageError?.let { err ->
        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
      }

      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          if (nameError != null && it.isNotBlank()) nameError = null
        },
        label = { Text("Item / Service Name *") },
        isError = nameError != null,
        supportingText = nameError?.let { err -> { Text(err) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = nextFocusActions,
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
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = unit,
          onValueChange = { unit = it.uppercase().take(10) },
          label = { Text("Unit (PCS/KG)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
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
          value = altUnit,
          onValueChange = { altUnit = it.uppercase().take(10) },
          label = { Text("Alt Unit (e.g. BOX)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          modifier = Modifier.weight(1f).testTag("item_alt_unit_input"),
        )
        OutlinedTextField(
          value = altConvText,
          onValueChange = { altConvText = it },
          label = { Text("1 Alt = ? $unit") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("item_alt_conv_input"),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = saleRupees,
          onValueChange = { saleRupees = it },
          label = { Text("Sale Price (₹) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("item_sale_price_input"),
        )
        OutlinedTextField(
          value = purchaseRupees,
          onValueChange = { purchaseRupees = it },
          label = { Text("Purchase Price (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = mrpRupees,
          onValueChange = { mrpRupees = it },
          label = { Text("MRP (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = wholesaleRupees,
          onValueChange = { wholesaleRupees = it },
          label = { Text("Wholesale ₹") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = wholesaleMinText,
          onValueChange = { wholesaleMinText = it },
          label = { Text("Min Qty") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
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

      FullRowToggleItem(
        label = "Sale Price is GST Inclusive",
        checked = taxInclusive,
        onCheckedChange = { taxInclusive = it },
      )
      FullRowToggleItem(
        label = "Purchase Price is GST Inclusive",
        checked = purchaseTaxInclusive,
        onCheckedChange = { purchaseTaxInclusive = it },
        modifier = Modifier.testTag("purchase_tax_inclusive_switch"),
      )

      if (itemType == "PRODUCT") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = stockText,
            onValueChange = { stockText = it },
            label = { Text("Opening / Current Stock") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            keyboardActions = nextFocusActions,
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = alertText,
            onValueChange = { alertText = it },
            label = { Text("Low Stock Alert") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            keyboardActions = nextFocusActions,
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
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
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
          keyboardOptions = KeyboardOptions(imeAction = if (itemType == "PRODUCT") ImeAction.Next else ImeAction.Done),
          keyboardActions = if (itemType == "PRODUCT") nextFocusActions else doneFocusActions,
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
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = nextFocusActions,
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = cessText,
            onValueChange = { cessText = it },
            label = { Text("Cess %") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = doneFocusActions,
            singleLine = true,
            modifier = Modifier.weight(0.8f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = { showExpiryPicker = true },
            modifier = Modifier.weight(1f).testTag("item_expiry_date_btn"),
          ) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null)
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            Text(expiryMs?.let { "Expiry: ${dateFmt.format(Date(it))}" } ?: "Set Expiry Date (Optional)")
          }
          if (expiryMs != null) {
            TextButton(onClick = { expiryMs = null }) { Text("Clear") }
          }
        }
        FullRowToggleItem(
          label = "Track Serial / IMEI Numbers",
          checked = serialTracking,
          onCheckedChange = { serialTracking = it },
        )
      }

      val itemCats = categories.filter { it.categoryType == "ITEM" }
      if (itemCats.isNotEmpty() || onCreateCategory != null) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          itemCats.forEach { cat ->
            FilterChip(
              selected = categoryId == cat.id,
              onClick = { categoryId = if (categoryId == cat.id) "" else cat.id },
              label = { Text(cat.name) },
            )
          }
          if (onCreateCategory != null) {
            FilterChip(
              selected = false,
              onClick = { showCreateCatDialog = true },
              label = { Text(strings.createCategory) },
              modifier = Modifier.testTag("create_item_category_chip"),
            )
          }
        }
      }

      if (templateItemFieldLabels.isNotEmpty() || itemCustomFields.isNotEmpty()) {
        Text("Custom Attributes (${itemCustomFields.size})", style = MaterialTheme.typography.labelLarge)
        if (templateItemFieldLabels.isNotEmpty()) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            templateItemFieldLabels.forEach { presetLabel ->
              FilterChip(
                selected = newAttrKey == presetLabel,
                onClick = { newAttrKey = presetLabel },
                label = { Text("+ $presetLabel") },
              )
            }
          }
        }
        itemCustomFields.toList().forEach { (k, v) ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("$k: $v", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { itemCustomFields.remove(k) }) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove attribute")
            }
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = newAttrKey,
            onValueChange = { newAttrKey = it.take(30) },
            label = { Text("Attribute") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = newAttrVal,
            onValueChange = { newAttrVal = it.take(60) },
            label = { Text("Value") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = {
            if (newAttrKey.isNotBlank() && newAttrVal.isNotBlank()) {
              itemCustomFields[newAttrKey.trim()] = newAttrVal.trim()
              newAttrKey = ""
              newAttrVal = ""
            }
          }) { Text("Add") }
        }
      }

      Button(
        onClick = {
          if (name.trim().isEmpty()) {
            nameError = "Item name is required"
            return@Button
          }
          val saleP = GstCalculator.parseRupeesToPaise(saleRupees)
          val purchP = GstCalculator.parseRupeesToPaise(purchaseRupees)
          val stockM = GstCalculator.parseQtyToMilli(stockText)
          val alertM = GstCalculator.parseQtyToMilli(alertText)
          val parsedAltConv = GstCalculator.parseQtyToMilli(altConvText).takeIf { it > 0L } ?: 1000L
          val mrpP = GstCalculator.parseRupeesToPaise(mrpRupees)
          val wholeP = GstCalculator.parseRupeesToPaise(wholesaleRupees)
          val wholeMinM = GstCalculator.parseQtyToMilli(wholesaleMinText)
          val cessBps = ((cessText.toDoubleOrNull() ?: 0.0) * 100).toInt().coerceIn(0, 10000)
          val finalBarcode = barcodeValue.ifBlank { sku }
          val finalAltUnit = altUnit.trim().uppercase()
          val encodedItemAttrs = BusinessConfigCodec.encodeLineColumnValues(itemCustomFields)
          if (onSaveWithCustomFields != null) {
            onSaveWithCustomFields(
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
              mrpP,
              wholeP,
              wholeMinM,
              cessBps,
              finalBarcode,
              finalAltUnit,
              parsedAltConv,
              batchNo.trim(),
              serialTracking,
              expiryMs,
              imageUri,
              purchaseTaxInclusive,
              encodedItemAttrs,
            )
          } else if (onSaveFull != null) {
            onSaveFull(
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
              mrpP,
              wholeP,
              wholeMinM,
              cessBps,
              finalBarcode,
              finalAltUnit,
              parsedAltConv,
              batchNo.trim(),
              serialTracking,
              expiryMs,
              imageUri,
              purchaseTaxInclusive,
            )
          } else if (onSaveExtended != null) {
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
              mrpP,
              wholeP,
              wholeMinM,
              cessBps,
              finalBarcode,
              finalAltUnit,
              parsedAltConv,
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
        onClick = { if (isDirty) showDiscardConfirm = true else onDismiss() },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Cancel")
      }
      if (onDelete != null) {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()
        TextButton(
          onClick = { showDeleteConfirm = true },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Filled.DeleteOutline, contentDescription = null)
          Spacer(modifier = Modifier.padding(horizontal = 4.dp))
          Text("Delete Item")
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }

  if (showExpiryPicker) {
    val state = rememberDatePickerState(initialSelectedDateMillis = expiryMs ?: System.currentTimeMillis())
    DatePickerDialog(
      onDismissRequest = { showExpiryPicker = false },
      confirmButton = {
        TextButton(onClick = {
          expiryMs = state.selectedDateMillis
          showExpiryPicker = false
        }) { Text(strings.saveLabel) }
      },
      dismissButton = {
        TextButton(onClick = { showExpiryPicker = false }) { Text(strings.cancelLabel) }
      },
    ) { DatePicker(state = state) }
  }

  if (showDeleteConfirm && onDelete != null) {
    KarobarBottomSheetDialog(
      title = "Delete Item?",
      onDismissRequest = { showDeleteConfirm = false },
    ) {
      Text(
        "Remove \"${existing?.name ?: "this item"}\" from active catalogue? Past invoices remain unchanged.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      OutlinedButton(
        onClick = { showDeleteConfirm = false },
        modifier = Modifier.fillMaxWidth(),
      ) { Text(strings.cancelLabel) }
      Button(
        onClick = {
          showDeleteConfirm = false
          onDelete()
        },
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
        modifier = Modifier.fillMaxWidth(),
      ) { Text(strings.deleteLabel) }
    }
  }

  if (showDiscardConfirm) {
    KarobarBottomSheetDialog(
      title = "Discard unsaved item changes?",
      onDismissRequest = { showDiscardConfirm = false },
    ) {
      Text(
        "You have unsaved edits in this item form.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = { showDiscardConfirm = false },
          modifier = Modifier.weight(1f),
        ) { Text("Keep Editing") }
        Button(
          onClick = { showDiscardConfirm = false; onDismiss() },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
          modifier = Modifier.weight(1f),
        ) { Text("Discard") }
      }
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

  if (showCreateCatDialog && onCreateCategory != null) {
    var catName by remember { mutableStateOf("") }
    KarobarBottomSheetDialog(
      title = "Create Item Category",
      onDismissRequest = { showCreateCatDialog = false },
    ) {
      OutlinedTextField(
        value = catName,
        onValueChange = { catName = it },
        label = { Text("Category Name *") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
          if (catName.isNotBlank()) {
            onCreateCategory(catName.trim())
            showCreateCatDialog = false
          }
        }),
        modifier = Modifier.fillMaxWidth().testTag("item_category_name_input"),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = { showCreateCatDialog = false },
          modifier = Modifier.weight(1f),
        ) { Text(strings.cancelLabel) }
        Button(
          onClick = {
            if (catName.isNotBlank()) {
              onCreateCategory(catName.trim())
              showCreateCatDialog = false
            }
          },
          modifier = Modifier.weight(1f).testTag("confirm_create_item_category"),
        ) { Text(strings.saveLabel) }
      }
    }
  }
}
