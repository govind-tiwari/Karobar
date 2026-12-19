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
import androidx.compose.material.icons.filled.DeleteOutline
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
import com.example.data.local.ItemEntity
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceLineInput
import com.example.domain.SupplyType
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
  ) -> Unit,
) {
  val ledgerColors = LocalLedgerColors.current
  var selectedParty by remember(parties) { mutableStateOf(parties.firstOrNull()) }
  var gstInvoice by remember(business) { mutableStateOf(business.gstRegistered) }
  val lines = remember { mutableStateListOf<InvoiceLineInput>() }

  var discountRupees by remember { mutableStateOf("") }
  var extraChargesRupees by remember { mutableStateOf("") }
  var autoRoundOff by remember { mutableStateOf(true) }
  var paidRupees by remember { mutableStateOf("") }
  var paymentMode by remember { mutableStateOf("CASH") }
  var notes by remember { mutableStateOf("") }

  var showPartyPicker by remember { mutableStateOf(false) }
  var showQuickAddParty by remember { mutableStateOf(false) }
  var showAddLineSheet by remember { mutableStateOf(false) }

  val partyStateCode = selectedParty?.stateCode ?: business.stateCode
  val calculation =
    remember(
      lines.toList(),
      business.stateCode,
      partyStateCode,
      gstInvoice,
      discountRupees,
      extraChargesRupees,
      autoRoundOff,
    ) {
      GstCalculator.calculateInvoice(
        lines = lines.toList(),
        businessStateCode = business.stateCode,
        partyStateCode = partyStateCode,
        gstInvoice = gstInvoice,
        invoiceDiscountPaise = GstCalculator.parseRupeesToPaise(discountRupees),
        additionalChargesPaise = GstCalculator.parseRupeesToPaise(extraChargesRupees),
        autoRoundOff = autoRoundOff,
      )
    }

  val nextInvNum = "${business.invoicePrefix}${business.nextInvoiceNumber.toString().padStart(4, '0')}"

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("New Bill • $nextInvNum") },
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
              Button(
                onClick = { showAddLineSheet = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_line_item_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("Add Item")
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
                      "${GstCalculator.formatQty(computed.qtyMilli)} ${computed.unit} × ${GstCalculator.formatInr(computed.ratePaise)} • GST ${computed.taxRateBps / 100}%",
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
            onSaveInvoice(
              party,
              lines.toList(),
              gstInvoice,
              GstCalculator.parseRupeesToPaise(discountRupees),
              GstCalculator.parseRupeesToPaise(extraChargesRupees),
              autoRoundOff,
              GstCalculator.parseRupeesToPaise(paidRupees),
              paymentMode,
              notes,
            )
          },
          enabled = selectedParty != null && lines.isNotEmpty(),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("save_invoice_button"),
        ) {
          Text(
            "Save GST Bill",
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
      onDismiss = { showAddLineSheet = false },
      onAddLine = { line ->
        lines.add(line)
        showAddLineSheet = false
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
  onDismiss: () -> Unit,
  onAddLine: (InvoiceLineInput) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedItemId by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }
  var hsn by remember { mutableStateOf("") }
  var unit by remember { mutableStateOf("PCS") }
  var qtyText by remember { mutableStateOf("1") }
  var rateText by remember { mutableStateOf("") }
  var discountText by remember { mutableStateOf("") }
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
          catalogueItems.take(6).forEach { cat ->
            FilterChip(
              selected = selectedItemId == cat.id,
              onClick = {
                selectedItemId = cat.id
                name = cat.name
                hsn = cat.hsnSac
                unit = cat.unit
                rateText = GstCalculator.paiseToPlainRupees(cat.salePricePaise)
                taxBps = cat.taxRateBps
                taxInclusive = cat.taxInclusive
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

      Text("GST Slab", style = MaterialTheme.typography.labelMedium)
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
        Text("Rate includes GST", style = MaterialTheme.typography.bodyMedium)
        Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
      }

      Button(
        onClick = {
          val qtyMilli = GstCalculator.parseQtyToMilli(qtyText).coerceAtLeast(1L)
          val ratePaise = GstCalculator.parseRupeesToPaise(rateText)
          val discPaise = GstCalculator.parseRupeesToPaise(discountText)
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
