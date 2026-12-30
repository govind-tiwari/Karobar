package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.CategoryEntity
import com.example.data.local.PartyEntity
import com.example.data.remote.FreePublicApis
import com.example.domain.GstCalculator
import com.example.domain.IndianStates
import com.example.ocr.DeviceContactEntry
import com.example.ocr.OnDeviceOcrAndVoiceParser
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.PartyWithBalance
import com.example.ui.components.BackToTopButton
import com.example.ui.components.BottomSearchAndFilterDock
import com.example.ui.components.DualFloatingActionBar
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.HeartPopButton
import com.example.ui.components.IndianStatePicker
import com.example.ui.components.KarobarBottomSheetDialog
import com.example.ui.components.PartyAvatarBadge
import com.example.ui.components.StatusPill
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyMedium
import com.example.ui.theme.overscrollBounce
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartiesScreen(
  parties: List<PartyWithBalance>,
  defaultStateCode: String,
  openAddSheetInitially: Boolean,
  onConsumeInitialAddSheet: () -> Unit,
  onOpenPartyDetail: (String) -> Unit,
  onSaveParty: (
    existingId: String?,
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
  contentPadding: PaddingValues,
  categories: List<CategoryEntity> = emptyList(),
  onSavePartyExtended: ((
    existingId: String?,
    name: String,
    partyType: String,
    phone: String,
    email: String,
    gstin: String,
    stateCode: String,
    billingAddress: String,
    openingBalancePaise: Long,
    creditLimitPaise: Long,
    pan: String,
    creditPeriodDays: Int,
    categoryId: String,
    shippingAddress: String,
    notes: String,
  ) -> Unit)? = null,
  onSavePartyFull: ((
    existingId: String?,
    name: String,
    partyType: String,
    phone: String,
    email: String,
    gstin: String,
    stateCode: String,
    billingAddress: String,
    openingBalancePaise: Long,
    creditLimitPaise: Long,
    pan: String,
    creditPeriodDays: Int,
    categoryId: String,
    shippingAddress: String,
    notes: String,
    dobMs: Long?,
    contactPerson: String,
    customFieldsJson: String,
  ) -> Unit)? = null,
  onImportDeviceContacts: (List<DeviceContactEntry>) -> Unit = {},
  onImportPartiesCsv: (String) -> Unit = {},
  onShowMessage: (String) -> Unit = {},
  onCreateCategory: ((String) -> Unit)? = null,
  initialFilter: String = "ALL",
  onSendQuickReminder: ((PartyWithBalance) -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
  defaultCreditPeriodDays: Int = 15,
  templateCustomFieldLabels: List<String> = emptyList(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current
  var query by remember { mutableStateOf("") }
  var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
  var categoryFilter by remember { mutableStateOf("ALL") }
  var sortOrder by remember { mutableStateOf("NAME_ASC") }
  var showSortSheet by remember { mutableStateOf(false) }
  var showAddSheet by remember(openAddSheetInitially) { mutableStateOf(openAddSheetInitially) }
  val favPrefs = remember(context) {
    context.getSharedPreferences("karobar_fav_parties", android.content.Context.MODE_PRIVATE)
  }
  var favoriteIds by remember {
    mutableStateOf(favPrefs.getStringSet("ids", emptySet())?.toSet() ?: emptySet())
  }
  var showContactsSheet by remember { mutableStateOf(false) }
  var showContactsDeniedDialog by remember { mutableStateOf(false) }
  var deviceContacts by remember { mutableStateOf<List<DeviceContactEntry>>(emptyList()) }

  val contactsPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        scope.launch {
          deviceContacts = OnDeviceOcrAndVoiceParser.readDeviceContacts(context)
          showContactsSheet = true
        }
      } else {
        showContactsDeniedDialog = true
      }
    }

  val csvPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (!text.isNullOrBlank()) onImportPartiesCsv(text)
      }
    }

  val partyCategories = remember(categories) {
    categories.filter { !it.deleted && it.categoryType == "PARTY" }
  }
  val filtered =
    remember(parties, query, filter, categoryFilter, sortOrder) {
      val list = parties.filter { item ->
        val matchesQuery =
          query.isBlank() ||
            item.party.name.contains(query, ignoreCase = true) ||
            item.party.phone.contains(query, ignoreCase = true) ||
            item.party.gstin.contains(query, ignoreCase = true)
        val matchesType =
          when (filter) {
            "CUSTOMER" -> item.party.partyType in listOf("CUSTOMER", "BOTH")
            "SUPPLIER" -> item.party.partyType in listOf("SUPPLIER", "BOTH")
            "COLLECT" -> item.balancePaise > 0L
            "PAY" -> item.balancePaise < 0L
            else -> true
          }
        val matchesCat = categoryFilter == "ALL" || item.party.categoryId == categoryFilter
        matchesQuery && matchesType && matchesCat
      }
      when (sortOrder) {
        "NAME_DESC" -> list.sortedByDescending { it.party.name.lowercase() }
        "BAL_HIGH" -> list.sortedByDescending { kotlin.math.abs(it.balancePaise) }
        "BAL_LOW" -> list.sortedBy { kotlin.math.abs(it.balancePaise) }
        else -> list.sortedBy { it.party.name.lowercase() }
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
    modifier = Modifier.fillMaxSize().overscrollBounce(),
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
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.partiesTitle, style = MaterialTheme.typography.headlineSmall)
          IconButton(onClick = { csvPicker.launch("text/*") }) {
            Icon(Icons.Filled.UploadFile, contentDescription = "Import Parties CSV")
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
          title = if (parties.isEmpty()) strings.noPartiesYet else "No matching parties",
          subtitle = if (parties.isNotEmpty() && hasActiveFilters) "No parties match your current search or filter chips." else "Add customers and suppliers with their GSTIN and opening balance.",
          actionLabel = if (parties.isNotEmpty() && hasActiveFilters) "Clear Filters" else strings.addParty,
          onAction = {
            if (parties.isNotEmpty() && hasActiveFilters) {
              query = ""
              filter = "ALL"
              categoryFilter = "ALL"
            } else {
              showAddSheet = true
            }
          },
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }
    } else {
      items(filtered, key = { it.party.id }) { p ->
        val party = p.party
        FlobizSectionCard(
          cornerRadius = 10.dp,
          onClick = { onOpenPartyDetail(party.id) },
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("party_card_${party.name}"),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PartyAvatarBadge(
                  name = party.name,
                  size = 30.dp,
                  tintColor = when {
                    p.balancePaise > 0L -> ledgerColors.collect
                    p.balancePaise < 0L -> ledgerColors.pay
                    else -> MaterialTheme.colorScheme.primary
                  },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                      party.name,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusPill(
                      text = party.partyType,
                      containerColor = MaterialTheme.colorScheme.surfaceVariant,
                      contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  val sub =
                    buildList {
                      if (party.contactPerson.isNotBlank()) add(party.contactPerson)
                      if (party.phone.isNotBlank()) add(party.phone)
                      if (party.gstin.isNotBlank()) add(party.gstin) else add(party.stateName)
                    }.joinToString(" • ")
                  Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Column(horizontalAlignment = Alignment.End) {
                val balanceColor =
                  when {
                    p.balancePaise > 0L -> ledgerColors.collect
                    p.balancePaise < 0L -> ledgerColors.pay
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  }
                Text(
                  text = GstCalculator.formatInr(kotlin.math.abs(p.balancePaise)),
                  style = TabularMoneyMedium,
                  color = balanceColor,
                  maxLines = 1,
                  softWrap = false,
                )
                Text(
                  text =
                    when {
                      p.balancePaise > 0L -> "To Collect"
                      p.balancePaise < 0L -> "To Pay"
                      else -> "Settled"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = balanceColor,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }

            val isFav = party.id in favoriteIds
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              HeartPopButton(
                liked = isFav,
                onToggle = {
                  val next = if (isFav) favoriteIds - party.id else favoriteIds + party.id
                  favoriteIds = next
                  favPrefs.edit().putStringSet("ids", next).apply()
                },
                contentDescription = if (isFav) "Unfavorite ${party.name}" else "Favorite ${party.name}",
                testTag = "party_fav_${party.name}",
              )
              if (p.balancePaise > 0L && onSendQuickReminder != null) {
                TextButton(
                  onClick = { onSendQuickReminder(p) },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                  modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("party_quick_remind_${party.name}"),
                ) {
                  Icon(
                    Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = ledgerColors.whatsappTeal,
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                  Text("Send Reminder", style = MaterialTheme.typography.labelMedium, color = ledgerColors.whatsappTeal)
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
      secondaryLabel = "Import Contacts",
      secondaryIcon = Icons.Filled.Contacts,
      onSecondaryClick = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
          scope.launch {
            deviceContacts = OnDeviceOcrAndVoiceParser.readDeviceContacts(context)
            showContactsSheet = true
          }
        } else {
          contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
      },
      primaryLabel = strings.addParty,
      primaryIcon = Icons.Filled.Add,
      onPrimaryClick = { showAddSheet = true },
      primaryTestTag = "add_party_fab",
      modifier = Modifier.padding(bottom = 8.dp),
    )
    BottomSearchAndFilterDock(
      query = query,
      onQueryChange = { query = it },
      placeholder = strings.searchPartiesHint,
      searchTestTag = "search_parties_input",
      clearTestTag = "clear_parties_search_btn",
      activeFilterCount = activeFilterCount,
      onFilterClick = { showSortSheet = true },
      filterTestTag = "parties_filter_btn",
      filterContentDescription = "Filter and sort parties",
      bottomPadding = contentPadding.calculateBottomPadding(),
    )
  }
  }

  if (showContactsDeniedDialog) {
    KarobarBottomSheetDialog(
      title = "Contacts Permission Required",
      onDismissRequest = { showContactsDeniedDialog = false },
    ) {
      Text(
        "Allow Contacts access in App Settings to import customers and suppliers from your phonebook.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { showContactsDeniedDialog = false }, modifier = Modifier.weight(1f)) { Text("Cancel") }
        Button(
          onClick = {
            showContactsDeniedDialog = false
            com.example.ui.components.openAppPermissionSettings(context)
          },
          modifier = Modifier.weight(1f),
        ) { Text("App Settings") }
      }
    }
  }

  if (showSortSheet) {
    KarobarBottomSheetDialog(
      title = "Filter & Sort Parties",
      onDismissRequest = { showSortSheet = false },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Party Type & Balance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            "ALL" to strings.allLabel,
            "COLLECT" to strings.toCollect,
            "PAY" to strings.toPay,
            "CUSTOMER" to strings.customersLabel,
            "SUPPLIER" to strings.suppliersLabel,
          ).forEach { (key, label) ->
            FlobizFilterChip(
              selected = filter == key,
              onClick = { filter = key },
              label = label,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
        if (partyCategories.isNotEmpty()) {
          Text("Party Category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FlobizFilterChip(selected = categoryFilter == "ALL", onClick = { categoryFilter = "ALL" }, label = "All Categories")
            partyCategories.forEach { cat ->
              FlobizFilterChip(selected = categoryFilter == cat.id, onClick = { categoryFilter = cat.id }, label = cat.name)
            }
          }
        }
        Text("Sort Order", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            "NAME_ASC" to "Name (A to Z)",
            "NAME_DESC" to "Name (Z to A)",
            "BAL_HIGH" to "Balance (High to Low)",
            "BAL_LOW" to "Balance (Low to High)",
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

  if (showAddSheet) {
    PartyEditorBottomSheet(
      existing = null,
      defaultStateCode = defaultStateCode,
      categories = categories,
      onDismiss = {
        showAddSheet = false
        onConsumeInitialAddSheet()
      },
      onSave = { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit ->
        onSaveParty(null, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit)
        showAddSheet = false
        onConsumeInitialAddSheet()
      },
      onSaveExtended = if (onSavePartyExtended != null) {
        { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes ->
          onSavePartyExtended(null, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes)
          showAddSheet = false
          onConsumeInitialAddSheet()
        }
      } else null,
      onSaveFull = if (onSavePartyFull != null) {
        { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes, dobMs, contactPerson, customJson ->
          onSavePartyFull(null, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes, dobMs, contactPerson, customJson)
          showAddSheet = false
          onConsumeInitialAddSheet()
        }
      } else null,
      onCreateCategory = onCreateCategory,
      strings = strings,
      defaultCreditPeriodDays = defaultCreditPeriodDays,
      templateCustomFieldLabels = templateCustomFieldLabels,
    )
  }

  if (showContactsSheet) {
    val selected = remember(deviceContacts) { mutableStateListOf<DeviceContactEntry>() }
    ModalBottomSheet(onDismissRequest = { showContactsSheet = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Import Phone Contacts (${deviceContacts.size})", style = MaterialTheme.typography.titleLarge)
        if (deviceContacts.isEmpty()) {
          Text("No phone contacts with numbers found.")
        } else {
          LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(deviceContacts) { contact ->
              val checked = selected.contains(contact)
              Row(
                modifier = Modifier.fillMaxWidth().clickable {
                  if (checked) selected.remove(contact) else selected.add(contact)
                },
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(checked = checked, onCheckedChange = {
                  if (it) selected.add(contact) else selected.remove(contact)
                })
                Column {
                  Text(contact.name, style = MaterialTheme.typography.titleSmall)
                  Text(contact.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = {
                selected.clear()
                selected.addAll(deviceContacts.take(50))
              },
              modifier = Modifier.weight(1f),
            ) { Text("Select 50") }
            Button(
              onClick = {
                onImportDeviceContacts(selected.toList())
                showContactsSheet = false
              },
              enabled = selected.isNotEmpty(),
              modifier = Modifier.weight(1f),
            ) { Text("Import (${selected.size})") }
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyEditorBottomSheet(
  existing: PartyEntity?,
  defaultStateCode: String,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    partyType: String,
    phone: String,
    email: String,
    gstin: String,
    stateCode: String,
    billingAddress: String,
    openingBalancePaise: Long,
    creditLimitPaise: Long,
  ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
  categories: List<CategoryEntity> = emptyList(),
  onSaveExtended: ((
    name: String,
    partyType: String,
    phone: String,
    email: String,
    gstin: String,
    stateCode: String,
    billingAddress: String,
    openingBalancePaise: Long,
    creditLimitPaise: Long,
    pan: String,
    creditPeriodDays: Int,
    categoryId: String,
    shippingAddress: String,
    notes: String,
  ) -> Unit)? = null,
  onSaveFull: ((
    name: String,
    partyType: String,
    phone: String,
    email: String,
    gstin: String,
    stateCode: String,
    billingAddress: String,
    openingBalancePaise: Long,
    creditLimitPaise: Long,
    pan: String,
    creditPeriodDays: Int,
    categoryId: String,
    shippingAddress: String,
    notes: String,
    dobMs: Long?,
    contactPerson: String,
    customFieldsJson: String,
  ) -> Unit)? = null,
  onCreateCategory: ((String) -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
  defaultCreditPeriodDays: Int = 15,
  templateCustomFieldLabels: List<String> = emptyList(),
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showCreateCatDialog by remember { mutableStateOf(false) }
  var showDobPicker by remember { mutableStateOf(false) }
  var showDiscardConfirm by remember { mutableStateOf(false) }
  var showValidationError by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val nextFocusActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
  val doneFocusActions = KeyboardActions(onDone = { focusManager.clearFocus() })
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var partyType by remember(existing) { mutableStateOf(existing?.partyType ?: "CUSTOMER") }
  var phone by remember(existing) { mutableStateOf(existing?.phone ?: "") }
  var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
  var contactPerson by remember(existing) { mutableStateOf(existing?.contactPerson ?: "") }
  var gstin by remember(existing) { mutableStateOf(existing?.gstin ?: "") }
  var stateCode by remember(existing) {
    mutableStateOf(existing?.stateCode ?: defaultStateCode)
  }
  var pincode by remember { mutableStateOf("") }
  var pinStatus by remember { mutableStateOf<String?>(null) }
  var isLookingUpGstin by remember { mutableStateOf(false) }
  var gstinStatus by remember { mutableStateOf<String?>(null) }
  var address by remember(existing) { mutableStateOf(existing?.billingAddress ?: "") }
  var shippingAddress by remember(existing) { mutableStateOf(existing?.shippingAddress ?: "") }
  var pan by remember(existing) { mutableStateOf(existing?.pan ?: "") }
  var creditPeriodText by remember(existing, defaultCreditPeriodDays) {
    mutableStateOf(
      existing?.creditPeriodDays?.takeIf { it > 0 }?.toString()
        ?: defaultCreditPeriodDays.takeIf { existing == null && it > 0 }?.toString()
        ?: ""
    )
  }
  var categoryId by remember(existing) { mutableStateOf(existing?.categoryId ?: "") }
  var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
  var dobMs by remember(existing) { mutableStateOf(existing?.dobMs) }

  val customFields = remember(existing) {
    mutableStateListOf<Pair<String, String>>().apply {
      val json = existing?.customFieldsJson
      if (!json.isNullOrBlank()) {
        runCatching {
          val obj = JSONObject(json)
          obj.keys().forEach { k -> add(k to obj.optString(k)) }
        }
      }
    }
  }
  var newFieldKey by remember { mutableStateOf("") }
  var newFieldValue by remember { mutableStateOf("") }

  var openingBalanceDirection by remember(existing) {
    mutableStateOf(if ((existing?.openingBalancePaise ?: 0L) < 0L) "PAY" else "COLLECT")
  }
  var openingRupees by remember(existing) {
    mutableStateOf(
      existing?.openingBalancePaise?.let {
        if (it == 0L) "" else GstCalculator.paiseToPlainRupees(kotlin.math.abs(it))
      } ?: ""
    )
  }
  var creditLimitRupees by remember(existing) {
    mutableStateOf(
      existing?.creditLimitPaise?.let {
        if (it == 0L) "" else GstCalculator.paiseToPlainRupees(it)
      } ?: ""
    )
  }

  val isDirty =
    name != (existing?.name ?: "") ||
      phone != (existing?.phone ?: "") ||
      gstin != (existing?.gstin ?: "") ||
      address != (existing?.billingAddress ?: "") ||
      shippingAddress != (existing?.shippingAddress ?: "") ||
      contactPerson != (existing?.contactPerson ?: "") ||
      notes != (existing?.notes ?: "")

  BackHandler {
    if (isDirty) showDiscardConfirm = true else onDismiss()
  }

  ModalBottomSheet(
    onDismissRequest = { if (isDirty) showDiscardConfirm = true else onDismiss() },
    sheetState = sheetState,
  ) {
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
        if (existing == null) "Add Party" else "Edit Party",
        style = MaterialTheme.typography.headlineSmall,
      )

      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          if (it.isNotBlank()) showValidationError = false
        },
        label = { Text("Party / Business Name *") },
        isError = showValidationError && name.isBlank(),
        supportingText = {
          if (showValidationError && name.isBlank()) Text("Party name is required")
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = nextFocusActions,
        modifier = Modifier.fillMaxWidth().testTag("party_name_input"),
      )

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("CUSTOMER", "SUPPLIER", "BOTH").forEachIndexed { idx, type ->
          SegmentedButton(
            selected = partyType == type,
            onClick = { partyType = type },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
          ) {
            Text(type.lowercase().replaceFirstChar { it.uppercase() })
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it.take(15) },
          label = { Text("Phone") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = email,
          onValueChange = { email = it },
          label = { Text("Email") },
          isError = showValidationError && email.isNotBlank() && !email.contains("@"),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      OutlinedTextField(
        value = contactPerson,
        onValueChange = { contactPerson = it.take(120) },
        label = { Text("Contact Person (Optional)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = nextFocusActions,
        modifier = Modifier.fillMaxWidth().testTag("party_contact_person_input"),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = gstin,
          onValueChange = { raw ->
            val upper = raw.uppercase().take(15)
            gstin = upper
            gstinStatus = null
            IndianStates.fromGstin(upper)?.let { matched -> stateCode = matched.code }
            val autoPan = IndianStates.extractPanFromGstin(upper).orEmpty()
            if (autoPan.isNotBlank() && pan.isBlank()) pan = autoPan
          },
          label = { Text("Party GSTIN (Optional)") },
          isError = gstin.isNotBlank() && !IndianStates.isValidGstin(gstin),
          supportingText = {
            val statusMsg = gstinStatus
            when {
              gstin.isNotBlank() && !IndianStates.isValidGstin(gstin) -> Text("Invalid 15-character GSTIN format")
              statusMsg != null -> Text(statusMsg)
            }
          },
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("party_gstin_input"),
        )
        TextButton(
          enabled = gstin.length == 15 && IndianStates.isValidGstin(gstin) && !isLookingUpGstin,
          onClick = {
            val checkErr = IndianStates.validateGstinForLookup(gstin)
            if (checkErr != null) {
              gstinStatus = checkErr
              return@TextButton
            }
            isLookingUpGstin = true
            gstinStatus = strings.fetchingGstinLabel
            scope.launch {
              FreePublicApis.lookupGstin(gstin, forceRefresh = gstinStatus?.contains("Retry") == true || gstinStatus?.contains("error") == true).fold(
                onSuccess = { info ->
                  isLookingUpGstin = false
                  if (name.isBlank()) {
                    name = info.tradeName.ifBlank { info.legalName }
                  }
                  if (info.address.isNotBlank()) address = info.address
                  if (info.stateCode.isNotBlank()) stateCode = info.stateCode
                  if (info.pincode.isNotBlank()) pincode = info.pincode
                  gstinStatus = "${info.status.ifBlank { "Active" }} • ${info.taxpayerType}".trim(' ', '•')
                },
                onFailure = { e ->
                  isLookingUpGstin = false
                  gstinStatus = e.message ?: "Lookup failed. Tap Retry or fill manually."
                },
              )
            }
          },
          modifier = Modifier.testTag("verify_party_gstin_btn"),
        ) { Text(if (isLookingUpGstin) "..." else if (gstinStatus?.contains("failed") == true || gstinStatus?.contains("error") == true || gstinStatus?.contains("Retry") == true) "Retry" else strings.verifyGstinLabel, maxLines = 1, softWrap = false) }
      }

      IndianStatePicker(
        selectedStateCode = stateCode,
        onStateSelected = { stateCode = it.code },
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = pincode,
          onValueChange = { pincode = it.filter { ch -> ch.isDigit() }.take(6) },
          label = { Text("PIN Code (Auto-fill City & State)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        TextButton(
          enabled = pincode.length == 6,
          onClick = {
            pinStatus = "Looking up..."
            scope.launch {
              FreePublicApis.lookupPincode(pincode).fold(
                onSuccess = { res ->
                  if (res.stateCode != null) stateCode = res.stateCode
                  if (address.isBlank()) {
                    address = listOf(res.postOffice, res.district, res.stateName, res.pincode).filter { it.isNotBlank() }.joinToString(", ")
                  }
                  pinStatus = "${res.district}, ${res.stateName}"
                },
                onFailure = { pinStatus = it.message ?: "Lookup failed" },
              )
            }
          },
        ) { Text("Lookup") }
      }
      pinStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

      OutlinedTextField(
        value = address,
        onValueChange = { address = it },
        label = { Text("Billing Address") },
        maxLines = 2,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = nextFocusActions,
        modifier = Modifier.fillMaxWidth(),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = shippingAddress,
          onValueChange = { shippingAddress = it },
          label = { Text("Shipping Address") },
          maxLines = 2,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          modifier = Modifier.weight(1f).testTag("party_shipping_input"),
        )
        if (address.isNotBlank() && shippingAddress.isBlank()) {
          TextButton(onClick = { shippingAddress = address }) {
            Text("Same")
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = pan,
          onValueChange = { pan = it.uppercase().take(10) },
          label = { Text("PAN (Auto/Optional)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = creditPeriodText,
          onValueChange = { creditPeriodText = it.filter { c -> c.isDigit() }.take(3) },
          label = { Text("Credit Days") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      // Birthday / Anniversary Date Picker
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(Icons.Filled.Cake, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text(
            text = dobMs?.let { "DOB / Anniversary: ${dateFmt.format(Date(it))}" } ?: "Birthday / Anniversary (Optional)",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row {
          if (dobMs != null) {
            TextButton(onClick = { dobMs = null }) { Text("Clear") }
          }
          TextButton(onClick = { showDobPicker = true }) {
            Text(if (dobMs == null) "Pick Date" else "Change")
          }
        }
      }

      val partyCats = categories.filter { it.categoryType == "PARTY" }
      if (partyCats.isNotEmpty() || onCreateCategory != null) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          partyCats.forEach { cat ->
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
              modifier = Modifier.testTag("create_party_category_chip"),
            )
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = openingRupees,
          onValueChange = { openingRupees = it },
          label = { Text("Opening Balance (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = creditLimitRupees,
          onValueChange = { creditLimitRupees = it },
          label = { Text("Credit Limit (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("COLLECT" to "To Collect", "PAY" to "To Pay").forEachIndexed { idx, (key, label) ->
          SegmentedButton(
            selected = openingBalanceDirection == key,
            onClick = { openingBalanceDirection = key },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
          ) {
            Text(label)
          }
        }
      }

      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text("Internal Notes (Optional)") },
        maxLines = 2,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = doneFocusActions,
        modifier = Modifier.fillMaxWidth().testTag("party_notes_input"),
      )

      // Custom key-value fields (M-C01)
      Text("Custom Fields (${customFields.size})", style = MaterialTheme.typography.labelLarge)
      if (templateCustomFieldLabels.isNotEmpty()) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          templateCustomFieldLabels.forEach { presetLabel ->
            FilterChip(
              selected = newFieldKey == presetLabel,
              onClick = { newFieldKey = presetLabel },
              label = { Text("+ $presetLabel") },
            )
          }
        }
      }
      customFields.forEachIndexed { idx, (k, v) ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("$k: $v", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
          IconButton(onClick = { customFields.removeAt(idx) }) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove custom field")
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = newFieldKey,
          onValueChange = { newFieldKey = it.take(30) },
          label = { Text("Label (e.g. DL No)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = newFieldValue,
          onValueChange = { newFieldValue = it.take(60) },
          label = { Text("Value") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        TextButton(
          onClick = {
            if (newFieldKey.isNotBlank() && newFieldValue.isNotBlank()) {
              customFields.add(newFieldKey.trim() to newFieldValue.trim())
              newFieldKey = ""
              newFieldValue = ""
            }
          }
        ) { Text("Add") }
      }

      Button(
        onClick = {
          if (name.isBlank() || (gstin.isNotBlank() && !IndianStates.isValidGstin(gstin))) {
            showValidationError = true
            return@Button
          }
          val openMag = GstCalculator.parseRupeesToPaise(openingRupees)
          val signedOpen = if (openingBalanceDirection == "PAY") -openMag else openMag
          val creditPaise = GstCalculator.parseRupeesToPaise(creditLimitRupees)
          val resolvedPan = pan.trim().uppercase().ifBlank { IndianStates.extractPanFromGstin(gstin).orEmpty() }
          val customJson =
            if (customFields.isEmpty()) ""
            else JSONObject().apply { customFields.forEach { (k, v) -> put(k, v) } }.toString()

          if (onSaveFull != null) {
            onSaveFull(
              name,
              partyType,
              phone,
              email,
              gstin,
              stateCode,
              address,
              signedOpen,
              creditPaise,
              resolvedPan,
              creditPeriodText.toIntOrNull() ?: 0,
              categoryId,
              shippingAddress,
              notes,
              dobMs,
              contactPerson,
              customJson,
            )
          } else if (onSaveExtended != null) {
            onSaveExtended(
              name,
              partyType,
              phone,
              email,
              gstin,
              stateCode,
              address,
              signedOpen,
              creditPaise,
              resolvedPan,
              creditPeriodText.toIntOrNull() ?: 0,
              categoryId,
              shippingAddress,
              notes,
            )
          } else {
            onSave(name, partyType, phone, email, gstin, stateCode, address, signedOpen, creditPaise)
          }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_party_button"),
      ) {
        Text(if (existing == null) "Save Party" else "Update Party")
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }

  if (showDobPicker) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = dobMs)
    DatePickerDialog(
      onDismissRequest = { showDobPicker = false },
      confirmButton = {
        TextButton(onClick = {
          dobMs = pickerState.selectedDateMillis
          showDobPicker = false
        }) { Text(strings.saveLabel) }
      },
      dismissButton = {
        TextButton(onClick = { showDobPicker = false }) { Text(strings.cancelLabel) }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }

  if (showDiscardConfirm) {
    KarobarBottomSheetDialog(
      title = "Discard Unsaved Changes?",
      onDismissRequest = { showDiscardConfirm = false },
    ) {
      Text(
        "You have unsaved party details. Leave without saving?",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = { showDiscardConfirm = false },
          modifier = Modifier.weight(1f),
        ) { Text("Keep Editing") }
        Button(
          onClick = {
            showDiscardConfirm = false
            onDismiss()
          },
          colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
          modifier = Modifier.weight(1f),
        ) { Text("Discard") }
      }
    }
  }

  if (showCreateCatDialog && onCreateCategory != null) {
    var catName by remember { mutableStateOf("") }
    KarobarBottomSheetDialog(
      title = "Create Party Category",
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
        modifier = Modifier.fillMaxWidth().testTag("party_category_name_input"),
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
          modifier = Modifier.weight(1f).testTag("confirm_create_party_category"),
        ) { Text(strings.saveLabel) }
      }
    }
  }
}
