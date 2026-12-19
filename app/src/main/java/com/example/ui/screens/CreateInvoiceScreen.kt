package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.GodownEntity
import com.example.data.local.ItemEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceLineInput
import com.example.domain.PreSeededTaxRules
import com.example.domain.SourceTaxRule
import com.example.domain.SupplyType
import com.example.domain.SupportedCurrencies
import com.example.domain.VoucherType
import com.example.ocr.ParsedBillDraft
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateInvoiceScreen(
  business: BusinessEntity,
  parties: List<PartyEntity>,
  items: List<ItemEntity>,
  onBack: () -> Unit,
  onQuickCreateParty: (
    name: String,
    partyType: String,
    phone: String,
    email: String,
    gstin: String,
    stateCode: String,
    billingAddress: String,
    openingBalancePaise: Long,
    creditLimitPaise: Long,
    onCreated: (PartyEntity) -> Unit,
  ) -> Unit,
  onSaveInvoice: (
    party: PartyEntity,
    lines: List<InvoiceLineInput>,
    gstInvoice: Boolean,
    invoiceDiscountPaise: Long,
    additionalChargesPaise: Long,
    autoRoundOff: Boolean,
    paidAtCreationPaise: Long,
    paymentMode: String,
    notes: String,
  ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
  initialVoucherType: String = VoucherType.SALES_INVOICE.code,
  initialDraft: ParsedBillDraft? = null,
  godowns: List<GodownEntity> = emptyList(),
  partyItemPrices: List<PartyItemPriceEntity> = emptyList(),
  fxRates: Map<String, Double> = emptyMap(),
  onRefreshFxRates: () -> Unit = {},
  onShowMessage: (String) -> Unit = {},
  onSaveVoucher: ((
    voucherType: String,
    party: PartyEntity,
    lines: List<InvoiceLineInput>,
    gstInvoice: Boolean,
    invoiceDiscountPaise: Long,
    additionalChargesPaise: Long,
    autoRoundOff: Boolean,
    paidAtCreationPaise: Long,
    paymentMode: String,
    notes: String,
    tdsRateBps: Int,
    tcsRateBps: Int,
    taxSourceName: String,
    currencyCode: String,
    exchangeRate: Double,
    godownId: String,
  ) -> Unit)? = null,
) {
  val ledgerColors = LocalLedgerColors.current
  var voucherType by remember(initialVoucherType) { mutableStateOf(VoucherType.fromCode(initialVoucherType)) }
  var selectedParty by remember(parties) { mutableStateOf(parties.firstOrNull()) }
  var gstInvoice by remember(business) { mutableStateOf(business.gstRegistered) }
  val lines = remember { mutableStateListOf<InvoiceLineInput>() }

  var discountRupees by remember { mutableStateOf("") }
  var extraChargesRupees by remember { mutableStateOf("") }
  var autoRoundOff by remember { mutableStateOf(true) }
  var paidRupees by remember { mutableStateOf("") }
  var paymentMode by remember { mutableStateOf("CASH") }
  var notes by remember { mutableStateOf("") }
  var selectedTaxRule by remember { mutableStateOf<SourceTaxRule?>(null) }
  var currencyCode by remember { mutableStateOf("INR") }
  var selectedGodownId by remember(godowns) { mutableStateOf(godowns.firstOrNull { it.isDefault }?.id ?: godowns.firstOrNull()?.id.orEmpty()) }

  var showPartyPicker by remember { mutableStateOf(false) }
  var showQuickAddParty by remember { mutableStateOf(false) }
  var showAddLineSheet by remember { mutableStateOf(false) }
  var showBarcodeScanner by remember { mutableStateOf(false) }

  androidx.compose.runtime.LaunchedEffect(initialDraft) {
    if (initialDraft != null) {
      val matchParty =
        parties.firstOrNull {
          (initialDraft.detectedGstin.isNotBlank() && it.gstin.equals(initialDraft.detectedGstin, true)) ||
            (initialDraft.detectedPartyName.isNotBlank() && it.name.contains(initialDraft.detectedPartyName, true))
        }
      if (matchParty != null) selectedParty = matchParty
      if (initialDraft.detectedInvoiceNumber.isNotBlank()) {
        notes = "Ref: ${initialDraft.detectedInvoiceNumber}"
      }
      if (lines.isEmpty() && initialDraft.detectedLines.isNotEmpty()) {
        initialDraft.detectedLines.forEach { dLine ->
          val catItem = items.firstOrNull { it.name.contains(dLine.name, true) }
          lines.add(
            InvoiceLineInput(
              itemId = catItem?.id.orEmpty(),
              name = catItem?.name ?: dLine.name,
              hsnSac = catItem?.hsnSac.orEmpty(),
              unit = catItem?.unit ?: "PCS",
              qtyMilli = dLine.qtyMilli,
              ratePaise = if (dLine.ratePaise > 0L) dLine.ratePaise else (catItem?.salePricePaise ?: 0L),
              discountPaise = 0L,
              taxRateBps = catItem?.taxRateBps ?: 1800,
              taxInclusive = catItem?.taxInclusive ?: false,
              godownId = selectedGodownId,
            )
          )
        }
      }
    }
  }

  val partyStateCode = selectedParty?.stateCode ?: business.stateCode
  val tdsRateBps = if (selectedTaxRule?.taxType == "TDS") selectedTaxRule?.rateBps ?: 0 else 0
  val tcsRateBps = if (selectedTaxRule?.taxType == "TCS") selectedTaxRule?.rateBps ?: 0 else 0
  val effectiveGstFlag = gstInvoice && voucherType.isGstDocument
  val calculation =
    remember(
      lines.toList(),
      business.stateCode,
      partyStateCode,
      effectiveGstFlag,
      discountRupees,
      extraChargesRupees,
      autoRoundOff,
      tdsRateBps,
      tcsRateBps,
    ) {
      GstCalculator.calculateInvoice(
        lines = lines.toList(),
        businessStateCode = business.stateCode,
        partyStateCode = partyStateCode,
        gstInvoice = effectiveGstFlag,
        invoiceDiscountPaise = GstCalculator.parseRupeesToPaise(discountRupees),
        additionalChargesPaise = GstCalculator.parseRupeesToPaise(extraChargesRupees),
        autoRoundOff = autoRoundOff,
        tdsRateBps = tdsRateBps,
        tcsRateBps = tcsRateBps,
      )
    }

  val nextInvNum =
    if (voucherType == VoucherType.SALES_INVOICE) {
      "${business.invoicePrefix}${business.nextInvoiceNumber.toString().padStart(4, '0')}"
    } else {
      "${voucherType.defaultPrefix}AUTO"
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("New ${voucherType.shortLabel} • $nextInvNum") },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("create_invoice_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Voucher Type Selector
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          VoucherType.entries.forEach { vt ->
            FilterChip(
              selected = voucherType == vt,
              onClick = { voucherType = vt },
              label = { Text(vt.shortLabel) },
            )
          }
        }

        // Party & GST Type Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Customer / Party *", style = MaterialTheme.typography.titleMedium)
              StatusPill(
                text =
                  if (calculation.supplyType == SupplyType.INTRA_STATE) "CGST + SGST"
                  else "IGST",
                containerColor = ledgerColors.gstContainer,
                contentColor = ledgerColors.onGstContainer,
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { showPartyPicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("select_party_button"),
              ) {
                Text(selectedParty?.name ?: "Select Party")
              }
              OutlinedButton(
                onClick = { showQuickAddParty = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("quick_new_party_in_bill"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = "New Party")
                Text("New")
              }
            }

            selectedParty?.let { p ->
              Text(
                text =
                  "${p.stateName} (${p.stateCode})${if (p.gstin.isNotBlank()) " • GSTIN: ${p.gstin}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("GST Tax Invoice", style = MaterialTheme.typography.bodyMedium)
              Switch(
                checked = gstInvoice,
                onCheckedChange = { gstInvoice = it },
                modifier = Modifier.testTag("bill_gst_toggle"),
              )
            }
          }
        }

        // Line Items Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Items (${lines.size})", style = MaterialTheme.typography.titleMedium)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                  onClick = { showBarcodeScanner = true },
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan Barcode")
                }
                Button(
                  onClick = { showAddLineSheet = true },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("add_line_item_button"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null)
                  Text("Add Item")
                }
              }
            }

            if (lines.isEmpty()) {
              Text(
                text = "Tap Add Item to pick from your catalogue or enter a custom item.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              calculation.lines.forEachIndexed { idx, computed ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(computed.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${GstCalculator.formatQty(computed.qtyMilli)} ${computed.unit}${if (computed.freeQtyMilli > 0L) " (+${GstCalculator.formatQty(computed.freeQtyMilli)} free)" else ""} × ${GstCalculator.formatInr(computed.ratePaise)} • GST ${GstCalculator.formatTaxRate(computed.taxRateBps)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      GstCalculator.formatInr(computed.totalPaise),
                      style = TabularMoneyMedium,
                    )
                    IconButton(onClick = { lines.removeAt(idx) }) {
                      Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Remove ${computed.name}",
                      )
                    }
                  }
                }
                if (idx < calculation.lines.lastIndex) {
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
              }
            }
          }
        }

        // Charges, Discounts & Payment Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("Adjustments & Payment", style = MaterialTheme.typography.titleMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                value = discountRupees,
                onValueChange = { discountRupees = it },
                label = { Text("Bill Discount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = extraChargesRupees,
                onValueChange = { extraChargesRupees = it },
                label = { Text("Shipping / Extra (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Auto Round-Off to Nearest ₹1", style = MaterialTheme.typography.bodyMedium)
              Switch(checked = autoRoundOff, onCheckedChange = { autoRoundOff = it })
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = paidRupees,
                onValueChange = { paidRupees = it },
                label = { Text("Amount Received (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("invoice_paid_amount_input"),
              )
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              OutlinedButton(
                onClick = {
                  paidRupees = GstCalculator.paiseToPlainRupees(calculation.grandTotalPaise)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("mark_full_paid_btn"),
              ) {
                Text("Full Paid")
              }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              listOf("CASH", "UPI", "BANK").forEachIndexed { idx, mode ->
                SegmentedButton(
                  selected = paymentMode == mode,
                  onClick = { paymentMode = mode },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                ) {
                  Text(mode)
                }
              }
            }

            OutlinedTextField(
              value = notes,
              onValueChange = { notes = it },
              label = { Text("Bill Notes (Optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            Text("TDS / TCS (Optional)", style = MaterialTheme.typography.labelMedium)
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FilterChip(
                selected = selectedTaxRule == null,
                onClick = { selectedTaxRule = null },
                label = { Text("None") },
              )
              PreSeededTaxRules.all.forEach { rule ->
                FilterChip(
                  selected = selectedTaxRule?.id == rule.id,
                  onClick = { selectedTaxRule = rule },
                  label = { Text("${rule.taxType} ${rule.section} (${GstCalculator.formatTaxRate(rule.rateBps)})") },
                )
              }
            }

            if (business.isGodownEnabled && godowns.isNotEmpty()) {
              Text("Godown / Warehouse", style = MaterialTheme.typography.labelMedium)
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                godowns.forEach { g ->
                  FilterChip(
                    selected = selectedGodownId == g.id,
                    onClick = { selectedGodownId = g.id },
                    label = { Text(g.name) },
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Currency ($currencyCode)", style = MaterialTheme.typography.labelMedium)
              OutlinedButton(onClick = onRefreshFxRates, shape = RoundedCornerShape(10.dp)) {
                Icon(Icons.Filled.CurrencyExchange, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                Text("Live FX")
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              SupportedCurrencies.all.forEach { cur ->
                val rate = fxRates[cur.code] ?: cur.defaultInrRate
                FilterChip(
                  selected = currencyCode == cur.code,
                  onClick = { currencyCode = cur.code },
                  label = { Text(if (cur.code == "INR") "INR ₹" else "${cur.code} (${String.format("%.1f", rate)})") },
                )
              }
            }
          }
        }

        // Live Tax & Grand Total Summary Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SummaryLine("Taxable Subtotal", GstCalculator.formatInr(calculation.subtotalPaise))
            if (calculation.cgstPaise > 0L) {
              SummaryLine("CGST", GstCalculator.formatInr(calculation.cgstPaise))
              SummaryLine("SGST", GstCalculator.formatInr(calculation.sgstPaise))
            }
            if (calculation.igstPaise > 0L) {
              SummaryLine("IGST", GstCalculator.formatInr(calculation.igstPaise))
            }
            if (calculation.cessPaise > 0L) {
              SummaryLine("Cess", GstCalculator.formatInr(calculation.cessPaise))
            }
            if (calculation.tdsPaise > 0L) {
              SummaryLine("TDS Deducted", "-${GstCalculator.formatInr(calculation.tdsPaise)}")
            }
            if (calculation.tcsPaise > 0L) {
              SummaryLine("TCS Collected", GstCalculator.formatInr(calculation.tcsPaise))
            }
            if (calculation.roundOffPaise != 0L) {
              SummaryLine(
                "Round Off",
                GstCalculator.formatInr(calculation.roundOffPaise, includeSign = true),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "Grand Total",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                GstCalculator.formatInr(calculation.grandTotalPaise),
                style = TabularMoneyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }

        Button(
          onClick = {
            val party = selectedParty ?: return@Button
            val fxRate = fxRates[currencyCode] ?: SupportedCurrencies.find(currencyCode).defaultInrRate
            val handler = onSaveVoucher
            if (handler != null) {
              handler(
                voucherType.code,
                party,
                lines.toList(),
                effectiveGstFlag,
                GstCalculator.parseRupeesToPaise(discountRupees),
                GstCalculator.parseRupeesToPaise(extraChargesRupees),
                autoRoundOff,
                if (voucherType.partyBalanceSign == 0) 0L else GstCalculator.parseRupeesToPaise(paidRupees),
                paymentMode,
                notes,
                tdsRateBps,
                tcsRateBps,
                selectedTaxRule?.name.orEmpty(),
                currencyCode,
                fxRate,
                selectedGodownId,
              )
            } else {
              onSaveInvoice(
                party,
                lines.toList(),
                effectiveGstFlag,
                GstCalculator.parseRupeesToPaise(discountRupees),
                GstCalculator.parseRupeesToPaise(extraChargesRupees),
                autoRoundOff,
                GstCalculator.parseRupeesToPaise(paidRupees),
                paymentMode,
                notes,
              )
            }
          },
          enabled = selectedParty != null && lines.isNotEmpty(),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_invoice_button"),
        ) {
          Text(
            "Save ${voucherType.shortLabel}",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          )
        }

        Spacer(modifier = Modifier.height(24.dp))
      }
    }
  }

  if (showPartyPicker) {
    ModalBottomSheet(onDismissRequest = { showPartyPicker = false }) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text("Select Party", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(10.dp))
        if (parties.isEmpty()) {
          Text("No parties found. Tap New to create one.")
        } else {
          LazyColumn(
            modifier = Modifier.height(320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(parties, key = { it.id }) { party ->
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                  Modifier.fillMaxWidth().clickable {
                    selectedParty = party
                    showPartyPicker = false
                  },
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Text(party.name, style = MaterialTheme.typography.titleMedium)
                  Text(
                    "${party.stateName} (${party.stateCode})${if (party.gstin.isNotBlank()) " • ${party.gstin}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  if (showQuickAddParty) {
    PartyEditorBottomSheet(
      existing = null,
      defaultStateCode = business.stateCode,
      onDismiss = { showQuickAddParty = false },
      onSave = { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit ->
        onQuickCreateParty(
          name,
          type,
          phone,
          email,
          gstin,
          stateCode,
          addr,
          openBal,
          creditLimit,
        ) { created ->
          selectedParty = created
          showQuickAddParty = false
        }
      },
    )
  }

  if (showAddLineSheet) {
    AddInvoiceLineBottomSheet(
      catalogueItems = items,
      selectedPartyId = selectedParty?.id.orEmpty(),
      isPurchaseVoucher = voucherType == VoucherType.PURCHASE || voucherType == VoucherType.PURCHASE_ORDER || voucherType == VoucherType.DEBIT_NOTE,
      partyItemPrices = partyItemPrices,
      godownId = selectedGodownId,
      onDismiss = { showAddLineSheet = false },
      onAddLine = { line ->
        lines.add(line)
        showAddLineSheet = false
      },
    )
  }

  if (showBarcodeScanner) {
    BarcodeScannerSheet(
      title = "Scan Item Barcode",
      onDismiss = { showBarcodeScanner = false },
      onBarcodeDetected = { code ->
        showBarcodeScanner = false
        val matched = items.firstOrNull { it.barcodeValue.equals(code, true) || it.sku.equals(code, true) }
        if (matched != null) {
          val customRate =
            partyItemPrices.firstOrNull { it.partyId == selectedParty?.id && it.itemId == matched.id }?.customPricePaise
          val baseRate =
            customRate
              ?: if (voucherType == VoucherType.PURCHASE || voucherType == VoucherType.PURCHASE_ORDER) {
                matched.purchasePricePaise
              } else {
                matched.salePricePaise
              }
          lines.add(
            InvoiceLineInput(
              itemId = matched.id,
              name = matched.name,
              hsnSac = matched.hsnSac,
              unit = matched.unit,
              qtyMilli = 1000L,
              ratePaise = baseRate,
              discountPaise = 0L,
              taxRateBps = matched.taxRateBps,
              taxInclusive = matched.taxInclusive,
              cessRateBps = matched.cessRateBps,
              batchNo = matched.batchNo,
              godownId = selectedGodownId,
            )
          )
          onShowMessage("Added ${matched.name}")
        } else {
          onShowMessage("No catalogue item matches barcode: $code")
        }
      },
    )
  }
}

@Composable
private fun SummaryLine(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onPrimaryContainer,
    )
    Text(
      text = value,
      style = TabularMoneyMedium,
      color = MaterialTheme.colorScheme.onPrimaryContainer,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddInvoiceLineBottomSheet(
  catalogueItems: List<ItemEntity>,
  selectedPartyId: String = "",
  isPurchaseVoucher: Boolean = false,
  partyItemPrices: List<PartyItemPriceEntity> = emptyList(),
  godownId: String = "",
  onDismiss: () -> Unit,
  onAddLine: (InvoiceLineInput) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedItemId by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }
  var hsn by remember { mutableStateOf("") }
  var unit by remember { mutableStateOf("PCS") }
  var qtyText by remember { mutableStateOf("1") }
  var freeQtyText by remember { mutableStateOf("") }
  var rateText by remember { mutableStateOf("") }
  var discountText by remember { mutableStateOf("") }
  var batchNo by remember { mutableStateOf("") }
  var cessText by remember { mutableStateOf("") }
  var taxBps by remember { mutableIntStateOf(1800) }
  var taxInclusive by remember { mutableStateOf(false) }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Add Line Item", style = MaterialTheme.typography.headlineSmall)

      if (catalogueItems.isNotEmpty()) {
        Text("Pick from Catalogue", style = MaterialTheme.typography.labelMedium)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          catalogueItems.take(8).forEach { cat ->
            FilterChip(
              selected = selectedItemId == cat.id,
              onClick = {
                selectedItemId = cat.id
                name = cat.name
                hsn = cat.hsnSac
                unit = cat.unit
                val customRate = partyItemPrices.firstOrNull { it.partyId == selectedPartyId && it.itemId == cat.id }?.customPricePaise
                val pickedPaise =
                  when {
                    isPurchaseVoucher && cat.purchasePricePaise > 0L -> cat.purchasePricePaise
                    customRate != null -> customRate
                    else -> cat.salePricePaise
                  }
                rateText = GstCalculator.paiseToPlainRupees(pickedPaise)
                taxBps = cat.taxRateBps
                taxInclusive = cat.taxInclusive
                batchNo = cat.batchNo
                cessText = if (cat.cessRateBps > 0) "${cat.cessRateBps / 100.0}" else ""
              },
              label = { Text(cat.name) },
            )
          }
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Item / Description *") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("line_item_name_input"),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = qtyText,
          onValueChange = { qtyText = it },
          label = { Text("Qty") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("line_item_qty_input"),
        )
        OutlinedTextField(
          value = rateText,
          onValueChange = { rateText = it },
          label = { Text("Rate (₹) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("line_item_rate_input"),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = discountText,
          onValueChange = { discountText = it },
          label = { Text("Discount (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = hsn,
          onValueChange = { hsn = it.take(12) },
          label = { Text("HSN / SAC") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = freeQtyText,
          onValueChange = { freeQtyText = it },
          label = { Text("Free Qty") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = cessText,
          onValueChange = { cessText = it },
          label = { Text("Cess %") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = batchNo,
          onValueChange = { batchNo = it },
          label = { Text("Batch #") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Text("GST Slab", style = MaterialTheme.typography.labelMedium)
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
        Text("Rate includes GST", style = MaterialTheme.typography.bodyMedium)
        Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
      }

      Button(
        onClick = {
          val qtyMilli = GstCalculator.parseQtyToMilli(qtyText).coerceAtLeast(1L)
          val freeQtyMilli = GstCalculator.parseQtyToMilli(freeQtyText).coerceAtLeast(0L)
          val ratePaise = GstCalculator.parseRupeesToPaise(rateText)
          val discPaise = GstCalculator.parseRupeesToPaise(discountText)
          val cessBps = ((cessText.toDoubleOrNull() ?: 0.0) * 100).toInt().coerceIn(0, 10000)
          if (name.trim().isNotEmpty()) {
            onAddLine(
              InvoiceLineInput(
                itemId = selectedItemId,
                name = name.trim(),
                hsnSac = hsn.trim(),
                unit = unit.ifBlank { "PCS" },
                qtyMilli = qtyMilli,
                ratePaise = ratePaise,
                discountPaise = discPaise,
                taxRateBps = taxBps,
                taxInclusive = taxInclusive,
                cessRateBps = cessBps,
                freeQtyMilli = freeQtyMilli,
                batchNo = batchNo.trim(),
                godownId = godownId,
              )
            )
          }
        },
        enabled = name.isNotBlank(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("confirm_add_line_btn"),
      ) {
        Text("Add to Bill")
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}
