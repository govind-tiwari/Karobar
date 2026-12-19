package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.ui.PartyWithBalance
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.IndianStatePicker
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyMedium
import kotlinx.coroutines.launch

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
  onImportDeviceContacts: (List<DeviceContactEntry>) -> Unit = {},
  onImportPartiesCsv: (String) -> Unit = {},
  onShowMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current
  var query by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf("ALL") }
  var showAddSheet by remember(openAddSheetInitially) { mutableStateOf(openAddSheetInitially) }
  var showContactsSheet by remember { mutableStateOf(false) }
  var deviceContacts by remember { mutableStateOf<List<DeviceContactEntry>>(emptyList()) }

  val contactsPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        scope.launch {
          deviceContacts = OnDeviceOcrAndVoiceParser.readDeviceContacts(context)
          showContactsSheet = true
        }
      } else {
        onShowMessage("Contacts permission required to import phonebook parties")
      }
    }

  val csvPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
      if (uri != null) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (!text.isNullOrBlank()) onImportPartiesCsv(text)
      }
    }

  val filtered =
    remember(parties, query, filter) {
      parties.filter { item ->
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
          Text("Parties & Khata", style = MaterialTheme.typography.headlineSmall)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
              onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                  PackageManager.PERMISSION_GRANTED
                ) {
                  scope.launch {
                    deviceContacts = OnDeviceOcrAndVoiceParser.readDeviceContacts(context)
                    showContactsSheet = true
                  }
                } else {
                  contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
              }
            ) {
              Icon(Icons.Filled.Contacts, contentDescription = "Import from Contacts")
            }
            IconButton(onClick = { csvPicker.launch("text/*") }) {
              Icon(Icons.Filled.UploadFile, contentDescription = "Import Parties CSV")
            }
            FloatingActionButton(
              onClick = { showAddSheet = true },
              containerColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.testTag("add_party_fab"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = "Add Party")
            }
          }
        }

        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search name, phone, or GSTIN") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("search_parties_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(
            "ALL" to "All",
            "CUSTOMER" to "Customers",
            "SUPPLIER" to "Suppliers",
            "COLLECT" to "To Collect",
            "PAY" to "To Pay",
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
          title = if (parties.isEmpty()) "No parties yet" else "No matching parties",
          subtitle = "Add customers and suppliers with their GSTIN and opening balance.",
          actionLabel = "Add First Party",
          onAction = { showAddSheet = true },
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }
    } else {
      items(filtered, key = { it.party.id }) { p ->
        val party = p.party
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier =
            Modifier.widthIn(max = 720.dp)
              .fillMaxWidth()
              .clickable { onOpenPartyDetail(party.id) }
              .testTag("party_card_${party.name}"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(party.name, style = MaterialTheme.typography.titleMedium)
                StatusPill(
                  text = party.partyType,
                  containerColor = MaterialTheme.colorScheme.surfaceVariant,
                  contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              val sub =
                buildList {
                  if (party.phone.isNotBlank()) add(party.phone)
                  if (party.gstin.isNotBlank()) add(party.gstin) else add(party.stateName)
                }.joinToString(" • ")
              Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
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
              )
            }
          }
        }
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
    )
  }

  if (showContactsSheet) {
    val selected = remember(deviceContacts) { mutableStateListOf<DeviceContactEntry>() }
    ModalBottomSheet(onDismissRequest = { showContactsSheet = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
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
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var partyType by remember(existing) { mutableStateOf(existing?.partyType ?: "CUSTOMER") }
  var phone by remember(existing) { mutableStateOf(existing?.phone ?: "") }
  var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
  var gstin by remember(existing) { mutableStateOf(existing?.gstin ?: "") }
  var stateCode by remember(existing) {
    mutableStateOf(existing?.stateCode ?: defaultStateCode)
  }
  var pincode by remember { mutableStateOf("") }
  var pinStatus by remember { mutableStateOf<String?>(null) }
  var address by remember(existing) { mutableStateOf(existing?.billingAddress ?: "") }
  var shippingAddress by remember(existing) { mutableStateOf(existing?.shippingAddress ?: "") }
  var pan by remember(existing) { mutableStateOf(existing?.pan ?: "") }
  var creditPeriodText by remember(existing) {
    mutableStateOf(existing?.creditPeriodDays?.takeIf { it > 0 }?.toString() ?: "")
  }
  var categoryId by remember(existing) { mutableStateOf(existing?.categoryId ?: "") }
  var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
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

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        if (existing == null) "Add Party" else "Edit Party",
        style = MaterialTheme.typography.headlineSmall,
      )

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Party / Business Name *") },
        singleLine = true,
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
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = email,
          onValueChange = { email = it },
          label = { Text("Email") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      OutlinedTextField(
        value = gstin,
        onValueChange = { raw ->
          val upper = raw.uppercase().take(15)
          gstin = upper
          IndianStates.fromGstin(upper)?.let { matched -> stateCode = matched.code }
        },
        label = { Text("Party GSTIN (Optional)") },
        isError = gstin.isNotBlank() && !IndianStates.isValidGstin(gstin),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("party_gstin_input"),
      )

      IndianStatePicker(
        selectedStateCode = stateCode,
        onStateSelected = { stateCode = it.code },
      )

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = pincode,
          onValueChange = { pincode = it.filter { ch -> ch.isDigit() }.take(6) },
          label = { Text("PIN Code (Auto-fill City & State)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
        modifier = Modifier.fillMaxWidth(),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = pan,
          onValueChange = { pan = it.uppercase().take(10) },
          label = { Text("PAN (Optional)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = creditPeriodText,
          onValueChange = { creditPeriodText = it.filter { c -> c.isDigit() }.take(3) },
          label = { Text("Credit Days") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      if (categories.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          categories.filter { it.categoryType == "PARTY" }.forEach { cat ->
            FilterChip(
              selected = categoryId == cat.id,
              onClick = { categoryId = if (categoryId == cat.id) "" else cat.id },
              label = { Text(cat.name) },
            )
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = openingRupees,
          onValueChange = { openingRupees = it },
          label = { Text("Opening Balance (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = creditLimitRupees,
          onValueChange = { creditLimitRupees = it },
          label = { Text("Credit Limit (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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

      Button(
        onClick = {
          val openMag = GstCalculator.parseRupeesToPaise(openingRupees)
          val signedOpen = if (openingBalanceDirection == "PAY") -openMag else openMag
          val creditPaise = GstCalculator.parseRupeesToPaise(creditLimitRupees)
          if (onSaveExtended != null) {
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
              pan,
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
}
