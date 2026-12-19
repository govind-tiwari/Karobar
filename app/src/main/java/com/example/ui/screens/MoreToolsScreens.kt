package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AuditLogEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.ItemEntity
import com.example.data.local.PartyEntity
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.StaffMemberEntity
import com.example.domain.GstCalculator
import com.example.domain.RecurringLineSpec
import com.example.domain.RecurringScheduleHelper
import com.example.domain.StaffRole
import com.example.domain.VoucherType
import com.example.pdf.InvoicePdfGenerator
import com.example.pdf.QrAndBarcodeHelper
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.PartyWithBalance
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringBillsScreen(
  templates: List<RecurringTemplateEntity>,
  parties: List<PartyEntity>,
  items: List<ItemEntity>,
  onBack: () -> Unit,
  onSaveTemplate: (
    title: String,
    party: PartyEntity,
    voucherType: VoucherType,
    frequency: String,
    intervalCount: Int,
    lines: List<RecurringLineSpec>,
    notes: String,
  ) -> Unit,
  onToggleTemplate: (RecurringTemplateEntity) -> Unit,
  onDeleteTemplate: (RecurringTemplateEntity) -> Unit,
  onRunNow: (RecurringTemplateEntity) -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
  onUpdateTemplate: ((
    existingId: String,
    title: String,
    party: PartyEntity,
    voucherType: VoucherType,
    frequency: String,
    intervalCount: Int,
    lines: List<RecurringLineSpec>,
    notes: String,
  ) -> Unit)? = null,
) {
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showAddSheet by remember { mutableStateOf(false) }
  var editingTemplate by remember { mutableStateOf<RecurringTemplateEntity?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.recurringBillsLabel) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = { showAddSheet = true },
        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
        text = { Text("New Schedule") },
        modifier = Modifier.testTag("add_recurring_fab"),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding =
        PaddingValues(
          top = innerPadding.calculateTopPadding() + 12.dp,
          bottom = innerPadding.calculateBottomPadding() + 92.dp,
          start = 16.dp,
          end = 16.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (templates.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("No recurring schedules yet", style = MaterialTheme.typography.titleMedium)
              Text(
                "Automate monthly retainers, rent, AMC contracts, or weekly deliveries.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(templates, key = { it.id }) { tpl ->
          val lineCount = remember(tpl.linesJson) { RecurringScheduleHelper.decodeLines(tpl.linesJson).size }
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(tpl.title, style = MaterialTheme.typography.titleMedium)
                  Text(
                    "${tpl.partyName} • ${VoucherType.fromCode(tpl.voucherType).shortLabel} • $lineCount item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(checked = tpl.active, onCheckedChange = { onToggleTemplate(tpl) })
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StatusPill(
                  text = if (tpl.active) "Every ${tpl.intervalCount} ${tpl.frequency.lowercase()} • Next ${dateFmt.format(Date(tpl.nextRunMs))}" else "PAUSED • ${tpl.frequency.lowercase()}",
                  containerColor = if (tpl.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                  contentColor = if (tpl.active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row {
                  if (onUpdateTemplate != null) {
                    IconButton(onClick = { editingTemplate = tpl }) {
                      Icon(Icons.Filled.Edit, contentDescription = "Edit Schedule")
                    }
                  }
                  IconButton(onClick = { onRunNow(tpl) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Issue Bill Now", tint = MaterialTheme.colorScheme.primary)
                  }
                  IconButton(onClick = { onDeleteTemplate(tpl) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Schedule", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddSheet || editingTemplate != null) {
    val editTarget = editingTemplate
    AddRecurringTemplateSheet(
      existing = editTarget,
      parties = parties,
      items = items,
      onDismiss = {
        showAddSheet = false
        editingTemplate = null
      },
      onSave = { title, party, vType, freq, interval, lines, notes ->
        if (editTarget != null && onUpdateTemplate != null) {
          onUpdateTemplate(editTarget.id, title, party, vType, freq, interval, lines, notes)
        } else {
          onSaveTemplate(title, party, vType, freq, interval, lines, notes)
        }
        showAddSheet = false
        editingTemplate = null
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRecurringTemplateSheet(
  existing: RecurringTemplateEntity? = null,
  parties: List<PartyEntity>,
  items: List<ItemEntity>,
  onDismiss: () -> Unit,
  onSave: (String, PartyEntity, VoucherType, String, Int, List<RecurringLineSpec>, String) -> Unit,
) {
  var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
  var selectedParty by remember(parties, existing) {
    mutableStateOf(
      if (existing != null) parties.firstOrNull { it.id == existing.partyId } ?: parties.firstOrNull()
      else parties.firstOrNull()
    )
  }
  var voucherType by remember(existing) {
    mutableStateOf(if (existing != null) VoucherType.fromCode(existing.voucherType) else VoucherType.SALES_INVOICE)
  }
  var frequency by remember(existing) { mutableStateOf(existing?.frequency ?: "MONTHLY") }
  var intervalStr by remember(existing) { mutableStateOf((existing?.intervalCount ?: 1).toString()) }
  var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
  var customLineName by remember { mutableStateOf("") }
  var customRateRupees by remember { mutableStateOf("") }
  val chosenLines = remember(existing) {
    mutableStateListOf<RecurringLineSpec>().apply {
      if (existing != null) addAll(RecurringScheduleHelper.decodeLines(existing.linesJson))
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    LazyColumn(
      modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item { Text(if (existing == null) "New Recurring Schedule" else "Edit Recurring Schedule", style = MaterialTheme.typography.titleLarge) }
      item {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Schedule Title (e.g. Monthly Retainer) *") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      item {
        Text("Select Party", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          parties.forEach { p ->
            FilterChip(
              selected = selectedParty?.id == p.id,
              onClick = { selectedParty = p },
              label = { Text(p.name) },
            )
          }
        }
      }
      item {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(VoucherType.SALES_INVOICE, VoucherType.PURCHASE, VoucherType.QUOTATION, VoucherType.DELIVERY_CHALLAN).forEach { vt ->
            FilterChip(
              selected = voucherType == vt,
              onClick = { voucherType = vt },
              label = { Text(vt.shortLabel) },
            )
          }
        }
      }
      item {
        Text("Frequency", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf("DAILY", "WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY").forEach { f ->
            FilterChip(
              selected = frequency == f,
              onClick = { frequency = f },
              label = { Text(f) },
            )
          }
        }
      }
      item {
        OutlinedTextField(
          value = intervalStr,
          onValueChange = { intervalStr = it },
          label = { Text("Every N intervals") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (items.isNotEmpty()) {
        item {
          Text("Tap items to include (${chosenLines.size} selected)", style = MaterialTheme.typography.labelLarge)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items.forEach { it ->
              FilterChip(
                selected = chosenLines.any { l -> l.itemId == it.id },
                onClick = {
                  val idx = chosenLines.indexOfFirst { l -> l.itemId == it.id }
                  if (idx >= 0) chosenLines.removeAt(idx)
                  else {
                    chosenLines += RecurringLineSpec(
                      itemId = it.id,
                      name = it.name,
                      hsnSac = it.hsnSac,
                      unit = it.unit,
                      qtyMilli = 1000L,
                      ratePaise = it.salePricePaise,
                      taxRateBps = it.taxRateBps,
                      taxInclusive = it.taxInclusive,
                      cessRateBps = it.cessRateBps,
                    )
                  }
                },
                label = { Text("${it.name} (${GstCalculator.formatInr(it.salePricePaise)})") },
              )
            }
          }
        }
      }
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = customLineName,
            onValueChange = { customLineName = it },
            label = { Text("Or Custom Service") },
            singleLine = true,
            modifier = Modifier.weight(1.4f),
          )
          OutlinedTextField(
            value = customRateRupees,
            onValueChange = { customRateRupees = it },
            label = { Text("₹ Rate") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = {
              val rateP = GstCalculator.parseRupeesToPaise(customRateRupees)
              if (customLineName.isNotBlank() && rateP > 0L) {
                chosenLines += RecurringLineSpec(
                  itemId = "",
                  name = customLineName.trim(),
                  hsnSac = "9983",
                  unit = "NOS",
                  qtyMilli = 1000L,
                  ratePaise = rateP,
                  taxRateBps = 1800,
                )
                customLineName = ""
                customRateRupees = ""
              }
            },
          ) { Text("+") }
        }
      }
      item {
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Notes / Terms") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
      item {
        Button(
          onClick = {
            val party = selectedParty ?: return@Button
            onSave(
              title,
              party,
              voucherType,
              frequency,
              intervalStr.toIntOrNull()?.coerceAtLeast(1) ?: 1,
              chosenLines.toList(),
              notes,
            )
          },
          enabled = title.isNotBlank() && selectedParty != null && chosenLines.isNotEmpty(),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Save Recurring Schedule") }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessCardScreen(
  business: BusinessEntity,
  onBack: () -> Unit,
  onShowMessage: (String) -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val context = LocalContext.current
  val presets = remember(business.legalName) {
    listOf(
      "Business Card" to ("Greetings from ${business.legalName}" to "Quality products & GST-compliant service. Scan the UPI QR to pay instantly."),
      "Diwali" to ("Happy Diwali & Prosperous New Year!" to "Warm festive wishes from ${business.legalName}. Thank you for your continued trust!"),
      "Holi" to ("Happy Holi!" to "Wishing you vibrant success & happiness from all of us at ${business.legalName}."),
      "Eid" to ("Eid Mubarak!" to "Warm wishes of peace, joy, and prosperity from ${business.legalName}."),
      "New Year" to ("Happy New Year!" to "Thank you for partnering with ${business.legalName}. Looking forward to serving you!"),
    )
  }
  var selectedPreset by remember { mutableStateOf(presets.first().first) }
  var greetingHeader by remember { mutableStateOf(presets.first().second.first) }
  var greetingMessage by remember { mutableStateOf(presets.first().second.second) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.businessCardLabel) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding =
        PaddingValues(
          top = innerPadding.calculateTopPadding() + 12.dp,
          bottom = innerPadding.calculateBottomPadding() + 24.dp,
          start = 16.dp,
          end = 16.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Row(
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          presets.forEach { (label, pair) ->
            FilterChip(
              selected = selectedPreset == label,
              onClick = {
                selectedPreset = label
                greetingHeader = pair.first
                greetingMessage = pair.second
              },
              label = { Text(label) },
            )
          }
        }
      }
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(greetingHeader, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(business.legalName, style = MaterialTheme.typography.headlineSmall)
            if (business.tradeName.isNotBlank() && business.tradeName != business.legalName) {
              Text(business.tradeName, style = MaterialTheme.typography.bodyMedium)
            }
            if (business.gstin.isNotBlank()) {
              Text("GSTIN: ${business.gstin}", style = MaterialTheme.typography.bodySmall)
            }
            if (business.phone.isNotBlank() || business.email.isNotBlank()) {
              Text(listOf(business.phone, business.email).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
            }
            if (business.address.isNotBlank()) {
              Text(business.address, style = MaterialTheme.typography.bodySmall)
            }
            if (business.upiId.isNotBlank()) {
              Text("UPI ID: ${business.upiId}", style = MaterialTheme.typography.labelLarge)
            }
            Text(greetingMessage, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
      item {
        OutlinedTextField(
          value = greetingHeader,
          onValueChange = { greetingHeader = it },
          label = { Text("Card / Greeting Header") },
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        )
      }
      item {
        OutlinedTextField(
          value = greetingMessage,
          onValueChange = { greetingMessage = it },
          label = { Text("Personal Message") },
          minLines = 3,
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        )
      }
      item {
        Row(
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = {
              InvoicePdfGenerator.generateAndShareBusinessCardPdf(context, business, greetingHeader, greetingMessage).onFailure {
                onShowMessage("Card PDF failed: ${it.message}")
              }
            },
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Filled.Share, contentDescription = null)
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            Text("Share Card PDF")
          }
          OutlinedButton(
            onClick = {
              val upiText =
                if (business.upiId.isNotBlank()) "\nUPI: ${QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, 0L, business.legalName)}"
                else ""
              val text = "$greetingHeader\n\n${business.legalName}\n${business.phone} ${business.email}\n${business.address}$upiText\n\n$greetingMessage"
              context.startActivity(
                Intent.createChooser(
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                  },
                  "Share Greeting",
                )
              )
            },
            modifier = Modifier.weight(1f).height(48.dp),
          ) { Text("Share Text") }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkRemindersScreen(
  business: BusinessEntity,
  partiesWithBalance: List<PartyWithBalance>,
  onBack: () -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val debtors = remember(partiesWithBalance) { partiesWithBalance.filter { it.balancePaise > 0L }.sortedByDescending { it.balancePaise } }
  val remindedIds = remember { mutableStateListOf<String>() }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Bulk Reminders (${remindedIds.size}/${debtors.size})") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (debtors.isNotEmpty()) {
            TextButton(
              onClick = {
                val summary =
                  debtors.joinToString("\n") { d ->
                    "${d.party.name} (${d.party.phone.ifBlank { "No phone" }}): ${GstCalculator.formatInr(d.balancePaise)}"
                  }
                context.startActivity(
                  Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(Intent.EXTRA_SUBJECT, "Collection Summary - ${business.legalName}")
                      putExtra(Intent.EXTRA_TEXT, "Receivables Summary (${business.legalName}):\n\n$summary")
                    },
                    "Share Collection List",
                  )
                )
              }
            ) { Text("Share All") }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding =
        PaddingValues(
          top = innerPadding.calculateTopPadding() + 12.dp,
          bottom = innerPadding.calculateBottomPadding() + 24.dp,
          start = 16.dp,
          end = 16.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (debtors.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Text(
              "All party receivables are cleared. Nothing overdue to remind!",
              modifier = Modifier.padding(18.dp),
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      } else {
        items(debtors, key = { it.party.id }) { pwb ->
          val sent = pwb.party.id in remindedIds
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(pwb.party.name, style = MaterialTheme.typography.titleSmall)
                Text(
                  "${pwb.party.phone.ifBlank { "No phone" }} • Due ${GstCalculator.formatInr(pwb.balancePaise)}",
                  style = TabularMoneyMedium,
                  color = ledgerColors.collect,
                )
              }
              OutlinedButton(
                onClick = {
                  InvoicePdfGenerator.sharePaymentReminder(context, business, pwb.party, pwb.balancePaise)
                  if (!sent) remindedIds += pwb.party.id
                  onShowMessage("Prepared reminder for ${pwb.party.name}")
                },
              ) { Text(if (sent) "Reminded" else "WhatsApp") }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffAndAuditScreen(
  business: BusinessEntity,
  staffMembers: List<StaffMemberEntity>,
  activeStaffMember: StaffMemberEntity?,
  activeStaffRole: StaffRole,
  auditLogs: List<AuditLogEntity>,
  onBack: () -> Unit,
  onSaveStaff: (existing: StaffMemberEntity?, name: String, phone: String, role: StaffRole, pin: String) -> Unit,
  onDeleteStaff: (StaffMemberEntity) -> Unit,
  onSwitchStaff: (staff: StaffMemberEntity?, enteredPin: String, onResult: (Boolean) -> Unit) -> Unit,
  onSaveStaffWithRate: ((existing: StaffMemberEntity?, name: String, phone: String, role: StaffRole, pin: String, dailyRatePaise: Long, salaryCycle: String) -> Unit)? = null,
  onOpenAttendance: (() -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val dateFmt = remember { SimpleDateFormat("dd MMM yy, hh:mm a", Locale.ENGLISH) }
  var showAddStaff by remember { mutableStateOf(false) }
  var pendingSwitchStaff by remember { mutableStateOf<Pair<Boolean, StaffMemberEntity?>?>(null) }
  var pinInput by remember { mutableStateOf("") }
  var pinError by remember { mutableStateOf<String?>(null) }
  var auditQuery by remember { mutableStateOf("") }

  val filteredLogs =
    remember(auditLogs, auditQuery) {
      if (auditQuery.isBlank()) auditLogs
      else {
        val q = auditQuery.trim().lowercase()
        auditLogs.filter {
          it.action.lowercase().contains(q) ||
            it.staffName.lowercase().contains(q) ||
            it.summary.lowercase().contains(q)
        }
      }
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.staffAndRolesLabel) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      if (activeStaffRole.canManageStaff) {
        ExtendedFloatingActionButton(
          onClick = { showAddStaff = true },
          icon = { Icon(Icons.Filled.Add, contentDescription = null) },
          text = { Text("Add Staff") },
          modifier = Modifier.testTag("add_staff_fab"),
        )
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding =
        PaddingValues(
          top = innerPadding.calculateTopPadding() + 12.dp,
          bottom = innerPadding.calculateBottomPadding() + 92.dp,
          start = 16.dp,
          end = 16.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Active Operator", style = MaterialTheme.typography.labelMedium)
              Text(activeStaffMember?.name ?: "Owner (Admin)", style = MaterialTheme.typography.titleLarge)
              Text("${activeStaffRole.label} • ${activeStaffRole.description}", style = MaterialTheme.typography.bodySmall)
            }
            if (activeStaffMember != null) {
              OutlinedButton(
                onClick = {
                  if (business.pinHash.isNotBlank()) {
                    pinInput = ""
                    pinError = null
                    pendingSwitchStaff = true to null
                  } else {
                    onSwitchStaff(null, "") {}
                  }
                },
              ) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Owner")
              }
            }
          }
        }
      }

      if (staffMembers.isNotEmpty()) {
        item {
          Text("Team Members", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
        }
        items(staffMembers, key = { it.id }) { staff ->
          val role = StaffRole.fromCode(staff.role)
          val isCurrent = activeStaffMember?.id == staff.id
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(staff.name, style = MaterialTheme.typography.titleSmall)
                Text("${role.label}${if (staff.phone.isNotBlank()) " • ${staff.phone}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!isCurrent) {
                  OutlinedButton(
                    onClick = {
                      if (staff.pinHash.isNotBlank()) {
                        pinInput = ""
                        pinError = null
                        pendingSwitchStaff = true to staff
                      } else {
                        onSwitchStaff(staff, "") {}
                      }
                    },
                  ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                    Text("Switch")
                  }
                } else {
                  StatusPill("ACTIVE", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                }
                if (activeStaffRole.canManageStaff) {
                  IconButton(onClick = { onDeleteStaff(staff) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove staff", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }

      item {
        Text(strings.auditTrailLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
        OutlinedTextField(
          value = auditQuery,
          onValueChange = { auditQuery = it },
          label = { Text("Filter audit events...") },
          singleLine = true,
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        )
      }

      if (filteredLogs.isEmpty()) {
        item {
          Text("No audit entries recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      } else {
        items(filteredLogs.take(80), key = { it.id }) { log ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${log.action} • ${log.entityType}", style = MaterialTheme.typography.labelLarge)
                Text(dateFmt.format(Date(log.occurredAtMs)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text("By ${log.staffName}: ${log.summary}", style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }
    }
  }

  pendingSwitchStaff?.let { (_, targetStaff) ->
    AlertDialog(
      onDismissRequest = { pendingSwitchStaff = null },
      title = { Text(if (targetStaff == null) "Enter Admin PIN" else "Enter PIN for ${targetStaff.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = pinInput,
            onValueChange = { pinInput = it; pinError = null },
            label = { Text("PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = pinError != null,
            supportingText = pinError?.let { msg -> { Text(msg) } },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSwitchStaff(targetStaff, pinInput) { ok ->
              if (ok) pendingSwitchStaff = null else pinError = "Incorrect PIN"
            }
          }
        ) { Text("Unlock & Switch") }
      },
      dismissButton = { TextButton(onClick = { pendingSwitchStaff = null }) { Text(strings.cancelLabel) } },
    )
  }

  if (showAddStaff) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(StaffRole.CASHIER) }
    var pin by remember { mutableStateOf("") }
    var dailyRateRupees by remember { mutableStateOf("500") }
    ModalBottomSheet(onDismissRequest = { showAddStaff = false }) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Add Staff Member", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Role & Permissions", style = MaterialTheme.typography.labelLarge)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          StaffRole.entries.forEach { r ->
            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label) })
          }
        }
        Text(role.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
          value = dailyRateRupees,
          onValueChange = { dailyRateRupees = it },
          label = { Text("Daily Wage Rate (₹ for Payroll)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = pin,
          onValueChange = { if (it.length <= 6) pin = it },
          label = { Text("4-6 Digit Operator PIN (optional)") },
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Button(
          onClick = {
            val ratePaise = GstCalculator.parseRupeesToPaise(dailyRateRupees)
            if (onSaveStaffWithRate != null) {
              onSaveStaffWithRate(null, name, phone, role, pin, ratePaise, "MONTHLY")
            } else {
              onSaveStaff(null, name, phone, role, pin)
            }
            showAddStaff = false
          },
          enabled = name.isNotBlank(),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Save Staff Member") }
        Spacer(modifier = Modifier.height(14.dp))
      }
    }
  }
}
