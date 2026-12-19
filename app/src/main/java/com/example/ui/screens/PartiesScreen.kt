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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.IndianStates
import com.example.ui.PartyWithBalance
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.IndianStatePicker
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyMedium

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
) {
  val ledgerColors = LocalLedgerColors.current
  var query by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf("ALL") }
  var showAddSheet by remember(openAddSheetInitially) { mutableStateOf(openAddSheetInitially) }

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
          FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("add_party_fab"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "Add Party")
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
      onDismiss = {
        showAddSheet = false
        onConsumeInitialAddSheet()
      },
      onSave = { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit ->
        onSaveParty(null, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit)
        showAddSheet = false
        onConsumeInitialAddSheet()
      },
    )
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
  ) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var partyType by remember(existing) { mutableStateOf(existing?.partyType ?: "CUSTOMER") }
  var phone by remember(existing) { mutableStateOf(existing?.phone ?: "") }
  var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
  var gstin by remember(existing) { mutableStateOf(existing?.gstin ?: "") }
  var stateCode by remember(existing) {
    mutableStateOf(existing?.stateCode ?: defaultStateCode)
  }
  var address by remember(existing) { mutableStateOf(existing?.billingAddress ?: "") }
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

      OutlinedTextField(
        value = address,
        onValueChange = { address = it },
        label = { Text("Billing Address") },
        maxLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )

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
          onSave(name, partyType, phone, email, gstin, stateCode, address, signedOpen, creditPaise)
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
