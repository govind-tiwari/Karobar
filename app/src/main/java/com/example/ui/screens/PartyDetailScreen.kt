package com.example.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.data.local.PartyReminderEntity
import com.example.data.local.PaymentAllocationInput
import com.example.data.local.PaymentEntity
import com.example.domain.GstCalculator
import com.example.domain.ReportsAndComplianceEngine
import com.example.domain.XlsxSheet
import com.example.domain.XlsxWorkbookWriter
import com.example.notifications.NotificationHelper
import com.example.notifications.NotificationScheduler
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.PartyWithBalance
import com.example.ui.components.InvoiceStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONObject

private sealed interface LedgerEntry {
  val dateMs: Long

  data class InvEntry(val item: InvoiceWithLines) : LedgerEntry {
    override val dateMs: Long = item.invoice.invoiceDateMs
  }

  data class PayEntry(val item: PaymentEntity) : LedgerEntry {
    override val dateMs: Long = item.paymentDateMs
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyDetailScreen(
  business: BusinessEntity,
  partyWithBalance: PartyWithBalance,
  invoices: List<InvoiceWithLines>,
  payments: List<PaymentEntity>,
  onBack: () -> Unit,
  onOpenInvoice: (String) -> Unit,
  onUpdateParty: (
    existingId: String,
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
  onDeleteParty: (PartyEntity) -> Unit,
  onRecordPayment: (
    party: PartyEntity,
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
  ) -> Unit,
  loyaltyEnabled: Boolean = false,
  reminders: List<PartyReminderEntity> = emptyList(),
  onAddReminder: (title: String, dueDateMs: Long) -> Unit = { _, _ -> },
  onToggleReminder: (reminderId: String, completed: Boolean) -> Unit = { _, _ -> },
  onRecordMultiPayment: ((
    party: PartyEntity,
    direction: String,
    paymentMode: String,
    totalAmountPaise: Long,
    allocations: List<PaymentAllocationInput>,
    referenceNo: String,
    notes: String,
  ) -> Unit)? = null,
  items: List<ItemEntity> = emptyList(),
  partyItemPrices: List<PartyItemPriceEntity> = emptyList(),
  onSavePartyItemPrice: (partyId: String, itemId: String, pricePaise: Long) -> Unit = { _, _, _ -> },
  onDeletePartyItemPrice: (priceId: String) -> Unit = {},
  categories: List<CategoryEntity> = emptyList(),
  bankAccounts: List<BankAccountEntity> = emptyList(),
  onUpdatePartyFull: ((
    existingId: String,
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
  onRecordPaymentFull: ((
    party: PartyEntity,
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
    accountId: String,
    chequeStatus: String,
    chequeDateMs: Long?,
    bankName: String,
  ) -> Unit)? = null,
  onRecordPaymentWithDiscount: ((
    party: PartyEntity,
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
    accountId: String,
    chequeStatus: String,
    chequeDateMs: Long?,
    bankName: String,
    discountPaise: Long,
  ) -> Unit)? = null,
  partyAddresses: List<com.example.data.local.PartyAddressEntity> = emptyList(),
  onSavePartyAddress: ((partyId: String, label: String, addressLine: String, city: String, stateCode: String, pincode: String, isDefault: Boolean) -> Unit)? = null,
  onDeletePartyAddress: ((com.example.data.local.PartyAddressEntity) -> Unit)? = null,
  onDeletePayment: ((PaymentEntity) -> Unit)? = null,
  onUpdatePayment: ((old: PaymentEntity, amountPaise: Long, mode: String, refNo: String, notes: String, discPaise: Long) -> Unit)? = null,
  onUpdatePartyAddress: ((existingId: String, partyId: String, label: String, addressLine: String, city: String, stateCode: String, pincode: String, isDefault: Boolean) -> Unit)? = null,
  onShowMessage: (String) -> Unit = {},
  strings: AppStrings = AppLocalization.forLang("en"),
  onMarkReminded: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val party = partyWithBalance.party
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  var showEditSheet by remember { mutableStateOf(false) }
  var showPaymentSheet by remember { mutableStateOf(false) }
  var showReminderDialog by remember { mutableStateOf(false) }
  var showCustomRateDialog by remember { mutableStateOf(false) }
  var showRunningLedger by remember { mutableStateOf(true) }
  var selectedDetailTab by remember { mutableIntStateOf(0) }
  var ledgerDatePreset by remember { mutableStateOf(ReportDateRangePreset.ALL) }
  var showAddAddressDialog by remember { mutableStateOf(false) }
  var editingAddress by remember { mutableStateOf<com.example.data.local.PartyAddressEntity?>(null) }
  var selectedPaymentDetail by remember { mutableStateOf<PaymentEntity?>(null) }

  val notificationPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) NotificationScheduler.triggerImmediateCheck(context)
    }

  val timeline =
    remember(invoices, payments) {
      (invoices.map { LedgerEntry.InvEntry(it) } + payments.map { LedgerEntry.PayEntry(it) })
        .sortedByDescending { it.dateMs }
    }
  val ledgerRows =
    remember(party, invoices, payments) {
      ReportsAndComplianceEngine.computePartyLedger(party, invoices, payments)
    }
  val (rangeStartMs, rangeEndMs) = remember(ledgerDatePreset) {
    resolveReportDateBounds(ledgerDatePreset, null, null)
  }
  val filteredLedgerRows = remember(ledgerRows, rangeStartMs, rangeEndMs) {
    ledgerRows.filter { row ->
      row.dateMs == 0L || ((rangeStartMs == null || row.dateMs >= rangeStartMs) && (rangeEndMs == null || row.dateMs <= rangeEndMs))
    }
  }
  val myAddresses = remember(partyAddresses, party.id) {
    partyAddresses.filter { it.partyId == party.id && !it.deleted }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(party.name) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("party_detail_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = { showEditSheet = true }, modifier = Modifier.testTag("edit_party_btn")) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit Party")
          }
          IconButton(
            onClick = {
              onDeleteParty(party)
              onBack()
            },
            modifier = Modifier.testTag("delete_party_btn"),
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Party")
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
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            val bal = partyWithBalance.balancePaise
            val balColor =
              when {
                bal > 0L -> ledgerColors.collect
                bal < 0L -> ledgerColors.pay
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              }
            Text(
              text =
                when {
                  bal > 0L -> "Net Balance (To Collect)"
                  bal < 0L -> "Net Balance (To Pay)"
                  else -> "Net Balance (Settled)"
                },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = GstCalculator.formatInr(kotlin.math.abs(bal)),
              style = TabularMoneyLarge,
              color = balColor,
            )

            Text(
              text =
                listOfNotNull(
                  party.contactPerson.takeIf { it.isNotBlank() }?.let { "Contact: $it" },
                  party.phone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                  party.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
                  party.pan.takeIf { it.isNotBlank() }?.let { "PAN: $it" },
                  "${party.stateName} (${party.stateCode})",
                ).joinToString(" • "),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (party.billingAddress.isNotBlank()) {
              Text("Billing: ${party.billingAddress}", style = MaterialTheme.typography.bodySmall)
            }
            if (party.shippingAddress.isNotBlank()) {
              Text("Shipping: ${party.shippingAddress}", style = MaterialTheme.typography.bodySmall)
            }
            if (party.dobMs != null) {
              Text(
                "DOB / Anniversary: ${dateFmt.format(Date(party.dobMs))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            if (party.notes.isNotBlank()) {
              Text(
                "Notes: ${party.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (party.customFieldsJson.isNotBlank()) {
              val parsedPairs = remember(party.customFieldsJson) {
                runCatching {
                  val obj = JSONObject(party.customFieldsJson)
                  obj.keys().asSequence().map { k -> "$k: ${obj.optString(k)}" }.toList()
                }.getOrDefault(emptyList())
              }
              if (parsedPairs.isNotEmpty()) {
                Text(
                  parsedPairs.joinToString(" • "),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (loyaltyEnabled) {
              Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                Text(
                  "Loyalty Points: ${party.loyaltyPoints} pts",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { showPaymentSheet = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("record_party_payment_btn"),
              ) {
                Icon(Icons.Filled.Payments, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Record Payment")
              }
              if (bal > 0L) {
                OutlinedButton(
                  onClick = {
                    InvoicePdfGenerator.sharePaymentReminder(context, business, party, bal)
                    onMarkReminded(party.id)
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).testTag("share_payment_reminder_btn"),
                ) {
                  Icon(Icons.Filled.Share, contentDescription = null)
                  Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                  Text("Remind")
                }
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(
                onClick = {
                  InvoicePdfGenerator.generateAndSharePartyStatementPdf(context, business, party, ledgerRows)
                    .onFailure { onShowMessage("PDF export failed: ${it.message}") }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("export_party_statement_pdf_btn"),
              ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("${strings.partyStatementLabel} PDF")
              }
              OutlinedButton(
                onClick = {
                  val sheetRows =
                    ledgerRows.map { r ->
                      listOf(
                        if (r.dateMs == 0L) "-" else dateFmt.format(Date(r.dateMs)),
                        r.voucherNo,
                        r.label,
                        GstCalculator.paiseToPlainRupees(r.debitPaise),
                        GstCalculator.paiseToPlainRupees(r.creditPaise),
                        GstCalculator.paiseToPlainRupees(r.runningBalancePaise),
                      )
                    }
                  val xlsx =
                    XlsxWorkbookWriter.writeWorkbookBytes(
                      listOf(
                        XlsxSheet(
                          name = party.name,
                          headers = listOf("Date", "Ref #", "Particulars", "Debit (INR)", "Credit (INR)", "Running Balance (INR)"),
                          rows = sheetRows,
                        )
                      )
                    )
                  InvoicePdfGenerator.shareBinaryExportFile(
                    context = context,
                    fileName = "statement_${party.name.replace(Regex("[^A-Za-z0-9]"), "_").take(20)}.xlsx",
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    bytes = xlsx,
                    chooserTitle = "Export Party Statement Excel",
                  ).onFailure { onShowMessage("Excel export failed: ${it.message}") }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("export_party_statement_xlsx_btn"),
              ) {
                Icon(Icons.Filled.TableChart, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Excel .xlsx")
              }
            }
          }
        }
      }

      item {
        val detailTabs = listOf(
          "Ledger (${filteredLedgerRows.size})",
          "Transactions (${timeline.size})",
          "Addresses & Info (${myAddresses.size})",
          "Custom Rates",
        )
        androidx.compose.material3.PrimaryScrollableTabRow(
          selectedTabIndex = selectedDetailTab,
          edgePadding = 0.dp,
          modifier = Modifier.widthIn(max = 720.dp),
        ) {
          detailTabs.forEachIndexed { idx, label ->
            androidx.compose.material3.Tab(
              selected = selectedDetailTab == idx,
              onClick = { selectedDetailTab = idx },
              text = { Text(label) },
            )
          }
        }
      }

      if (selectedDetailTab == 2) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                  "Saved Party Addresses (${myAddresses.size})",
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                if (onSavePartyAddress != null) {
                  TextButton(onClick = { showAddAddressDialog = true }, modifier = Modifier.testTag("add_party_address_btn")) {
                    Text("+ Add Address")
                  }
                }
              }
              if (myAddresses.isEmpty()) {
                Text("No secondary branch/delivery addresses saved yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              } else {
                myAddresses.forEach { addr ->
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("${addr.label}${if (addr.isDefault) " (Default)" else ""}", style = MaterialTheme.typography.titleSmall)
                      Text(
                        listOfNotNull(addr.addressLine, addr.city.takeIf { it.isNotBlank() }, addr.pincode.takeIf { it.isNotBlank() }).joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Row {
                      if (onUpdatePartyAddress != null) {
                        IconButton(onClick = { editingAddress = addr }) {
                          Icon(Icons.Filled.Edit, contentDescription = "Edit Address")
                        }
                      }
                      if (onDeletePartyAddress != null) {
                        IconButton(onClick = { onDeletePartyAddress(addr) }) {
                          Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove Address")
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (selectedDetailTab == 2) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(
                "Follow-up Reminders (${reminders.count { !it.completed }})",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = { showReminderDialog = true }) {
                Icon(Icons.Filled.AlarmAdd, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                Text("Add")
              }
            }
            if (reminders.isEmpty()) {
              Text("No reminders set for ${party.name}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
              reminders.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                  Checkbox(checked = r.completed, onCheckedChange = { onToggleReminder(r.id, it) })
                  Column(modifier = Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.bodyMedium)
                    Text("Due ${dateFmt.format(Date(r.remindAtMs))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }
          }
        }
      }
      }

      if (selectedDetailTab == 3) {
      item {
        val myCustomRates = remember(partyItemPrices, party.id) {
          partyItemPrices.filter { it.partyId == party.id }
        }
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "${strings.customRates} (${myCustomRates.size})",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = { showCustomRateDialog = true },
                enabled = items.isNotEmpty(),
                modifier = Modifier.testTag("add_custom_rate_btn"),
              ) {
                Icon(Icons.Filled.Sell, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                Text(strings.addRate)
              }
            }
            if (myCustomRates.isEmpty()) {
              Text(
                "Set special per-item prices applied automatically when billing ${party.name}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              myCustomRates.forEach { priceRow ->
                val itemName = items.firstOrNull { it.id == priceRow.itemId }?.name ?: "Item"
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(itemName, style = MaterialTheme.typography.bodyMedium)
                    Text(
                      "Custom Rate: ${GstCalculator.formatInr(priceRow.customPricePaise)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  IconButton(onClick = { onDeletePartyItemPrice(priceRow.id) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove custom rate")
                  }
                }
              }
            }
          }
        }
      }
      }

      if (selectedDetailTab == 0 || selectedDetailTab == 1) {
      item {
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
              ReportDateRangePreset.ALL to "All Time",
              ReportDateRangePreset.THIS_MONTH to "This Month",
              ReportDateRangePreset.LAST_MONTH to "Last Month",
              ReportDateRangePreset.THIS_QUARTER to "This Quarter",
            ).forEach { (preset, label) ->
              FilterChip(
                selected = ledgerDatePreset == preset,
                onClick = { ledgerDatePreset = preset },
                label = { Text(label) },
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              if (selectedDetailTab == 0 && showRunningLedger) "${strings.runningBalanceLabel} (${filteredLedgerRows.size})" else "Ledger Timeline (${timeline.size})",
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            FilterChip(
              selected = showRunningLedger && selectedDetailTab == 0,
              onClick = {
                if (selectedDetailTab == 1) selectedDetailTab = 0 else showRunningLedger = !showRunningLedger
              },
              label = { Text(if (selectedDetailTab == 0 && showRunningLedger) strings.runningBalanceLabel else "Cards") },
              modifier = Modifier.testTag("toggle_running_ledger_chip"),
            )
          }
        }
      }

      if (selectedDetailTab == 0 && showRunningLedger) {
        items(filteredLedgerRows.reversed(), key = { "bal_${it.id}_${it.voucherNo}" }) { row ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${row.label} • ${row.voucherNo}", style = MaterialTheme.typography.titleSmall)
                Text(
                  if (row.dateMs == 0L) "Opening" else dateFmt.format(Date(row.dateMs)),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                if (row.debitPaise > 0L) {
                  Text("+${GstCalculator.formatInr(row.debitPaise)}", style = TabularMoneyMedium, color = ledgerColors.collect)
                } else if (row.creditPaise > 0L) {
                  Text("-${GstCalculator.formatInr(row.creditPaise)}", style = TabularMoneyMedium, color = ledgerColors.pay)
                }
                Text(
                  "Bal: ${GstCalculator.formatInr(row.runningBalancePaise)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      } else {
        items(timeline) { entry ->
          when (entry) {
            is LedgerEntry.InvEntry -> {
              val inv = entry.item.invoice
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                  Modifier.widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .clickable { onOpenInvoice(inv.id) },
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text("${inv.voucherType} • ${inv.invoiceNumber}", style = MaterialTheme.typography.titleSmall)
                    Text(
                      dateFmt.format(Date(inv.invoiceDateMs)),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      GstCalculator.formatInr(inv.grandTotalPaise),
                      style = TabularMoneyMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    InvoiceStatusPill(inv.status)
                  }
                }
              }
            }
            is LedgerEntry.PayEntry -> {
              val pay = entry.item
              val isIn = pay.direction == "IN"
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().clickable { selectedPaymentDetail = pay },
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Text(
                        if (isIn) "Payment In • ${pay.paymentMode}" else "Payment Out • ${pay.paymentMode}",
                        style = MaterialTheme.typography.titleSmall,
                      )
                      if (pay.paymentMode == "CHEQUE") {
                        StatusPill(
                          text = pay.chequeStatus,
                          containerColor = MaterialTheme.colorScheme.secondaryContainer,
                          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                      }
                    }
                    Text(
                      "${dateFmt.format(Date(pay.paymentDateMs))}${if (pay.referenceNo.isNotBlank()) " • Ref: ${pay.referenceNo}" else ""}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      text = GstCalculator.formatInr(pay.amountPaise),
                      style = TabularMoneyMedium,
                      color = if (isIn) ledgerColors.collect else ledgerColors.pay,
                    )
                    IconButton(onClick = {
                      InvoicePdfGenerator.generateAndSharePaymentReceiptPdf(context, business, pay, party)
                        .onFailure { onShowMessage("Receipt PDF error: ${it.message}") }
                    }) {
                      Icon(Icons.Filled.PictureAsPdf, contentDescription = "Share Payment Receipt PDF")
                    }
                  }
                }
              }
            }
          }
        }
      }
      }
    }
  }

  if ((showAddAddressDialog || editingAddress != null) && onSavePartyAddress != null) {
    val editTarget = editingAddress
    var aLabel by remember(editTarget) { mutableStateOf(editTarget?.label ?: "Warehouse / Branch") }
    var aLine by remember(editTarget) { mutableStateOf(editTarget?.addressLine ?: "") }
    var aCity by remember(editTarget) { mutableStateOf(editTarget?.city ?: "") }
    var aPin by remember(editTarget) { mutableStateOf(editTarget?.pincode ?: "") }
    var aState by remember(editTarget) { mutableStateOf(editTarget?.stateCode ?: party.stateCode) }
    var aDef by remember(editTarget) { mutableStateOf(editTarget?.isDefault ?: myAddresses.isEmpty()) }
    AlertDialog(
      onDismissRequest = {
        showAddAddressDialog = false
        editingAddress = null
      },
      title = { Text(if (editTarget == null) "Add Delivery Address" else "Edit Delivery Address") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = aLabel, onValueChange = { aLabel = it }, label = { Text("Label (e.g. Branch 2)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = aLine, onValueChange = { aLine = it }, label = { Text("Street / Building Address *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = aCity, onValueChange = { aCity = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = aPin, onValueChange = { aPin = it }, label = { Text("Pincode") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = aDef, onCheckedChange = { aDef = it })
            Text("Set as default delivery address", style = MaterialTheme.typography.bodySmall)
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          if (aLine.isNotBlank()) {
            if (editTarget != null && onUpdatePartyAddress != null) {
              onUpdatePartyAddress(editTarget.id, party.id, aLabel, aLine, aCity, aState, aPin, aDef)
            } else {
              onSavePartyAddress(party.id, aLabel, aLine, aCity, aState, aPin, aDef)
            }
            showAddAddressDialog = false
            editingAddress = null
          }
        }) { Text(strings.saveLabel) }
      },
      dismissButton = {
        TextButton(onClick = {
          showAddAddressDialog = false
          editingAddress = null
        }) { Text(strings.cancelLabel) }
      },
    )
  }

  if (showEditSheet) {
    PartyEditorBottomSheet(
      existing = party,
      defaultStateCode = business.stateCode,
      categories = categories,
      onDismiss = { showEditSheet = false },
      onSave = { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit ->
        onUpdateParty(party.id, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit)
        showEditSheet = false
      },
      onSaveFull = if (onUpdatePartyFull != null) {
        { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes, dobMs, contactPerson, customJson ->
          onUpdatePartyFull(party.id, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes, dobMs, contactPerson, customJson)
          showEditSheet = false
        }
      } else null,
      strings = strings,
    )
  }

  if (showPaymentSheet) {
    RecordPaymentBottomSheet(
      party = party,
      unpaidInvoices =
        invoices.filter {
          it.invoice.status != "CANCELLED" && it.invoice.paidPaise < it.invoice.grandTotalPaise
        },
      bankAccounts = bankAccounts,
      onDismiss = { showPaymentSheet = false },
      onSave = { invoiceId, direction, mode, amountPaise, refNo, notes ->
        onRecordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes)
        showPaymentSheet = false
      },
      onSaveExtended = if (onRecordPaymentFull != null) {
        { invoiceId, direction, mode, amountPaise, refNo, notes, accId, chqStatus, chqDateMs, bName ->
          onRecordPaymentFull(party, invoiceId, direction, mode, amountPaise, refNo, notes, accId, chqStatus, chqDateMs, bName)
          showPaymentSheet = false
        }
      } else null,
      onSaveWithDiscount = if (onRecordPaymentWithDiscount != null) {
        { invoiceId, direction, mode, amountPaise, refNo, notes, accId, chqStatus, chqDateMs, bName, discPaise ->
          onRecordPaymentWithDiscount(party, invoiceId, direction, mode, amountPaise, refNo, notes, accId, chqStatus, chqDateMs, bName, discPaise)
          showPaymentSheet = false
        }
      } else null,
      onSaveMulti = if (onRecordMultiPayment != null) {
        { direction, mode, totalPaise, allocs, refNo, notes ->
          onRecordMultiPayment(party, direction, mode, totalPaise, allocs, refNo, notes)
          showPaymentSheet = false
        }
      } else null,
    )
  }

  selectedPaymentDetail?.let { pay ->
    var showEditPayDialog by remember(pay.id) { mutableStateOf(false) }
    var showDeletePayDialog by remember(pay.id) { mutableStateOf(false) }
    ModalBottomSheet(
      onDismissRequest = { selectedPaymentDetail = null },
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(if (pay.direction == "IN") "Payment Receipt Detail" else "Payment Out Detail", style = MaterialTheme.typography.titleLarge)
        Text(
          listOfNotNull(
            pay.receiptNumber.takeIf { it.isNotBlank() },
            pay.partyName,
            dateFmt.format(Date(pay.paymentDateMs)),
          ).joinToString(" • "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
          Text("Cash / Bank Amount", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
          Text(GstCalculator.formatInr(pay.amountPaise), style = TabularMoneyMedium, maxLines = 1, softWrap = false)
        }
        if (pay.discountPaise > 0L) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Settlement Discount", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(GstCalculator.formatInr(pay.discountPaise), style = TabularMoneyMedium, color = ledgerColors.collect, maxLines = 1, softWrap = false)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Total Bill Settled", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(GstCalculator.formatInr(pay.amountPaise + pay.discountPaise), style = TabularMoneyMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
          }
        }
        Text("Mode: ${pay.paymentMode}${if (pay.referenceNo.isNotBlank()) " • Ref: ${pay.referenceNo}" else ""}", style = MaterialTheme.typography.bodySmall)
        if (pay.bankName.isNotBlank()) Text("Bank: ${pay.bankName} (${pay.chequeStatus})", style = MaterialTheme.typography.bodySmall)
        if (pay.notes.isNotBlank()) Text("Notes: ${pay.notes}", style = MaterialTheme.typography.bodySmall)
        Button(
          onClick = {
            InvoicePdfGenerator.generateAndSharePaymentReceiptPdf(context, business, pay, party)
              .onFailure { onShowMessage("Receipt PDF error: ${it.message}") }
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("share_payment_voucher_pdf_btn"),
        ) {
          Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
          Spacer(modifier = Modifier.padding(horizontal = 4.dp))
          Text("Share Payment Receipt PDF")
        }
        if (onUpdatePayment != null || onDeletePayment != null) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onUpdatePayment != null) {
              OutlinedButton(
                onClick = { showEditPayDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("edit_payment_detail_btn"),
              ) { Text("Edit") }
            }
            if (onDeletePayment != null) {
              OutlinedButton(
                onClick = { showDeletePayDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("delete_payment_detail_btn"),
              ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
      }
    }

    if (showEditPayDialog && onUpdatePayment != null) {
      var amtStr by remember { mutableStateOf(GstCalculator.paiseToPlainRupees(pay.amountPaise)) }
      var discStr by remember { mutableStateOf(if (pay.discountPaise > 0L) GstCalculator.paiseToPlainRupees(pay.discountPaise) else "") }
      var refStr by remember { mutableStateOf(pay.referenceNo) }
      var noteStr by remember { mutableStateOf(pay.notes) }
      var editMode by remember { mutableStateOf(pay.paymentMode) }
      AlertDialog(
        onDismissRequest = { showEditPayDialog = false },
        title = { Text("Edit Payment ${pay.receiptNumber}") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Amount (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = discStr, onValueChange = { discStr = it }, label = { Text("Discount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("CASH", "UPI", "BANK", "CHEQUE", "CARD").forEach { m ->
                FilterChip(selected = editMode == m, onClick = { editMode = m }, label = { Text(m) })
              }
            }
            OutlinedTextField(value = refStr, onValueChange = { refStr = it }, label = { Text("Ref / UTR") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = noteStr, onValueChange = { noteStr = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
        },
        confirmButton = {
          Button(onClick = {
            onUpdatePayment(pay, GstCalculator.parseRupeesToPaise(amtStr), editMode, refStr, noteStr, GstCalculator.parseRupeesToPaise(discStr))
            showEditPayDialog = false
            selectedPaymentDetail = null
          }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { showEditPayDialog = false }) { Text("Cancel") } },
      )
    }

    if (showDeletePayDialog && onDeletePayment != null) {
      AlertDialog(
        onDismissRequest = { showDeletePayDialog = false },
        title = { Text("Delete Payment?") },
        text = { Text("Reverse ${GstCalculator.formatInr(pay.amountPaise)} from cash/bank account and restore invoice due balance?") },
        confirmButton = {
          Button(onClick = {
            onDeletePayment(pay)
            showDeletePayDialog = false
            selectedPaymentDetail = null
          }) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = { showDeletePayDialog = false }) { Text("Cancel") } },
      )
    }
  }

  if (showReminderDialog) {
    var remTitle by remember { mutableStateOf("Payment Follow-up: ${party.name}") }
    var daysAhead by remember { mutableStateOf(3) }
    AlertDialog(
      onDismissRequest = { showReminderDialog = false },
      title = { Text("Schedule Follow-up Reminder") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = remTitle, onValueChange = { remTitle = it }, label = { Text("Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf(1 to "Tomorrow", 3 to "3 Days", 7 to "1 Week").forEachIndexed { idx, (d, label) ->
              SegmentedButton(selected = daysAhead == d, onClick = { daysAhead = d }, shape = SegmentedButtonDefaults.itemShape(idx, 3)) {
                Text(label)
              }
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
          onAddReminder(remTitle.trim().ifBlank { "Payment follow-up" }, System.currentTimeMillis() + daysAhead * 86_400_000L)
          NotificationScheduler.triggerImmediateCheck(context)
          showReminderDialog = false
        }) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showReminderDialog = false }) { Text(strings.cancelLabel) } },
    )
  }

  if (showCustomRateDialog && items.isNotEmpty()) {
    var selectedItem by remember { mutableStateOf(items.first()) }
    var rateText by remember {
      mutableStateOf(
        partyItemPrices.firstOrNull { it.partyId == party.id && it.itemId == items.first().id }
          ?.let { GstCalculator.paiseToPlainRupees(it.customPricePaise) }
          ?: GstCalculator.paiseToPlainRupees(items.first().salePricePaise)
      )
    }
    AlertDialog(
      onDismissRequest = { showCustomRateDialog = false },
      title = { Text("${strings.customRates} • ${party.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Select Item", style = MaterialTheme.typography.labelLarge)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items.forEach { catItem ->
              FilterChip(
                selected = selectedItem.id == catItem.id,
                onClick = {
                  selectedItem = catItem
                  val existing = partyItemPrices.firstOrNull { it.partyId == party.id && it.itemId == catItem.id }
                  rateText = GstCalculator.paiseToPlainRupees(existing?.customPricePaise ?: catItem.salePricePaise)
                },
                label = { Text(catItem.name) },
              )
            }
          }
          OutlinedTextField(
            value = rateText,
            onValueChange = { rateText = it },
            label = { Text("Special Rate per ${selectedItem.unit} (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_rate_price_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val paise = GstCalculator.parseRupeesToPaise(rateText)
            if (paise > 0L) {
              onSavePartyItemPrice(party.id, selectedItem.id, paise)
              showCustomRateDialog = false
            }
          },
          modifier = Modifier.testTag("save_custom_rate_btn"),
        ) { Text(strings.saveLabel) }
      },
      dismissButton = {
        TextButton(onClick = { showCustomRateDialog = false }) { Text(strings.cancelLabel) }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentBottomSheet(
  party: PartyEntity,
  unpaidInvoices: List<InvoiceWithLines>,
  onDismiss: () -> Unit,
  onSave: (
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
  ) -> Unit = { _, _, _, _, _, _ -> },
  onSaveMulti: ((
    direction: String,
    paymentMode: String,
    totalAmountPaise: Long,
    allocations: List<PaymentAllocationInput>,
    referenceNo: String,
    notes: String,
  ) -> Unit)? = null,
  bankAccounts: List<BankAccountEntity> = emptyList(),
  onSaveExtended: ((
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
    accountId: String,
    chequeStatus: String,
    chequeDateMs: Long?,
    bankName: String,
  ) -> Unit)? = null,
  onSaveWithDiscount: ((
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
    accountId: String,
    chequeStatus: String,
    chequeDateMs: Long?,
    bankName: String,
    discountPaise: Long,
  ) -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var direction by remember { mutableStateOf("IN") }
  var mode by remember { mutableStateOf("UPI") }
  var accountId by remember(bankAccounts) { mutableStateOf(bankAccounts.firstOrNull()?.id.orEmpty()) }
  var selectedInvoiceId by remember { mutableStateOf(unpaidInvoices.firstOrNull()?.invoice?.id) }
  val multiSelectedIds = remember { mutableStateListOf<String>() }
  var amountRupees by remember {
    mutableStateOf(
      unpaidInvoices.firstOrNull()?.invoice?.let {
        GstCalculator.paiseToPlainRupees((it.grandTotalPaise - it.paidPaise).coerceAtLeast(0L))
      } ?: ""
    )
  }
  var discountRupees by remember { mutableStateOf("") }
  var referenceNo by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }
  var isPostDatedCheque by remember { mutableStateOf(false) }
  var chequeDateMs by remember { mutableStateOf<Long?>(System.currentTimeMillis()) }
  var chequeBankName by remember { mutableStateOf("") }
  var showChequeDatePicker by remember { mutableStateOf(false) }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Record Payment — ${party.name}", style = MaterialTheme.typography.headlineSmall)

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("IN" to "Payment In", "OUT" to "Payment Out").forEachIndexed { idx, (key, label) ->
          SegmentedButton(
            selected = direction == key,
            onClick = { direction = key },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
          ) {
            Text(label)
          }
        }
      }

      if (direction == "IN" && unpaidInvoices.isNotEmpty()) {
        Text("Link Bills (${unpaidInvoices.size} unpaid)", style = MaterialTheme.typography.labelMedium)
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          items(unpaidInvoices, key = { it.invoice.id }) { inv ->
            val due = (inv.invoice.grandTotalPaise - inv.invoice.paidPaise).coerceAtLeast(0L)
            val checked = multiSelectedIds.contains(inv.invoice.id) || (multiSelectedIds.isEmpty() && selectedInvoiceId == inv.invoice.id)
            Row(
              modifier = Modifier.fillMaxWidth().clickable {
                if (multiSelectedIds.contains(inv.invoice.id)) multiSelectedIds.remove(inv.invoice.id) else multiSelectedIds.add(inv.invoice.id)
                selectedInvoiceId = multiSelectedIds.firstOrNull()
                if (multiSelectedIds.isNotEmpty()) {
                  val sumDue = unpaidInvoices.filter { multiSelectedIds.contains(it.invoice.id) }.sumOf { (it.invoice.grandTotalPaise - it.invoice.paidPaise).coerceAtLeast(0L) }
                  amountRupees = GstCalculator.paiseToPlainRupees(sumDue)
                }
              },
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(checked = checked, onCheckedChange = { isChecked ->
                if (isChecked) {
                  if (!multiSelectedIds.contains(inv.invoice.id)) multiSelectedIds.add(inv.invoice.id)
                } else {
                  multiSelectedIds.remove(inv.invoice.id)
                }
                selectedInvoiceId = multiSelectedIds.firstOrNull()
                if (multiSelectedIds.isNotEmpty()) {
                  val sumDue = unpaidInvoices.filter { multiSelectedIds.contains(it.invoice.id) }.sumOf { (it.invoice.grandTotalPaise - it.invoice.paidPaise).coerceAtLeast(0L) }
                  amountRupees = GstCalculator.paiseToPlainRupees(sumDue)
                }
              })
              Text("${inv.invoice.invoiceNumber} • Due ${GstCalculator.formatInr(due)}", style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf("CASH", "UPI", "BANK", "CHEQUE", "CARD").forEach { m ->
          FilterChip(
            selected = mode == m,
            onClick = { mode = m },
            label = { Text(m) },
            modifier = Modifier.testTag("payment_mode_$m"),
          )
        }
      }

      if (bankAccounts.isNotEmpty()) {
        Text("Account", style = MaterialTheme.typography.labelMedium)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          bankAccounts.forEach { acc ->
            FilterChip(
              selected = accountId == acc.id,
              onClick = { accountId = acc.id },
              label = { Text("${acc.aliasName} (${acc.accountType})") },
              modifier = Modifier.testTag("payment_account_${acc.aliasName}"),
            )
          }
        }
      }

      if (mode == "CHEQUE") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Post-Dated / Pending Clearance", style = MaterialTheme.typography.bodyMedium)
            Text(
              "Pending cheques stay tracked until cleared",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = isPostDatedCheque,
            onCheckedChange = { isPostDatedCheque = it },
            modifier = Modifier.testTag("pdc_cheque_switch"),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = chequeBankName,
            onValueChange = { chequeBankName = it },
            label = { Text("Drawee Bank Name") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedButton(onClick = { showChequeDatePicker = true }) {
            Text(chequeDateMs?.let { dateFmt.format(Date(it)) } ?: "Cheque Date")
          }
        }
      }

      OutlinedTextField(
        value = amountRupees,
        onValueChange = { amountRupees = it },
        label = { Text("Amount (₹) *") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
      )

      if (onSaveWithDiscount != null) {
        OutlinedTextField(
          value = discountRupees,
          onValueChange = { discountRupees = it },
          label = { Text("Settlement Discount (₹ Optional)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("payment_discount_input"),
        )
      }

      OutlinedTextField(
        value = referenceNo,
        onValueChange = { referenceNo = it },
        label = { Text(if (mode == "CHEQUE") "Cheque No *" else "UTR / Ref No (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text("Notes (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      Button(
        onClick = {
          val paise = GstCalculator.parseRupeesToPaise(amountRupees)
          val discPaise = GstCalculator.parseRupeesToPaise(discountRupees)
          val chqStatus = if (mode == "CHEQUE" && isPostDatedCheque) "PENDING" else "CLEARED"
          if (onSaveMulti != null && multiSelectedIds.size > 1 && direction == "IN" && chqStatus == "CLEARED") {
            var remaining = paise + discPaise
            val allocs = mutableListOf<PaymentAllocationInput>()
            unpaidInvoices.filter { multiSelectedIds.contains(it.invoice.id) }.forEach { inv ->
              if (remaining > 0L) {
                val due = (inv.invoice.grandTotalPaise - inv.invoice.paidPaise).coerceAtLeast(0L)
                val take = minOf(remaining, due)
                if (take > 0L) {
                  allocs += PaymentAllocationInput(inv.invoice.id, take)
                  remaining -= take
                }
              }
            }
            onSaveMulti(direction, mode, paise, allocs, referenceNo, notes)
          } else if (onSaveWithDiscount != null) {
            onSaveWithDiscount(
              if (direction == "IN") selectedInvoiceId else null,
              direction,
              mode,
              paise,
              referenceNo,
              notes,
              accountId,
              chqStatus,
              if (mode == "CHEQUE") chequeDateMs else null,
              chequeBankName,
              discPaise,
            )
          } else if (onSaveExtended != null) {
            onSaveExtended(
              if (direction == "IN") selectedInvoiceId else null,
              direction,
              mode,
              paise,
              referenceNo,
              notes,
              accountId,
              chqStatus,
              if (mode == "CHEQUE") chequeDateMs else null,
              chequeBankName,
            )
          } else {
            onSave(
              if (direction == "IN") selectedInvoiceId else null,
              direction,
              mode,
              paise,
              referenceNo,
              notes,
            )
          }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_payment_button"),
      ) {
        Text("Save Payment")
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }

  if (showChequeDatePicker) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = chequeDateMs)
    DatePickerDialog(
      onDismissRequest = { showChequeDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          chequeDateMs = pickerState.selectedDateMillis
          showChequeDatePicker = false
        }) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { showChequeDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }
}
