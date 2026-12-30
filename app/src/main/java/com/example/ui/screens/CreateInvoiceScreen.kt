package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import com.example.domain.BusinessConfigCodec
import com.example.domain.NamedChargeItem
import androidx.compose.material.icons.filled.Print
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemBatchEntity
import com.example.data.local.ItemEntity
import com.example.data.local.ItemSerialEntity
import com.example.data.local.ItemVariantEntity
import com.example.data.local.PartyAddressEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceExtendedConfig
import com.example.domain.InvoiceLineInput
import com.example.domain.InvoiceTheme
import com.example.domain.PreSeededTaxRules
import com.example.domain.SourceTaxRule
import com.example.domain.SupplyType
import com.example.domain.SupportedCurrencies
import com.example.domain.VoucherType
import com.example.ocr.ParsedBillDraft
import com.example.pdf.InvoiceRenderOptions
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.PartyWithBalance
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.FullRowToggleItem
import com.example.ui.components.InvoiceBrandingCustomizationSection
import com.example.ui.components.PartyAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.KarobarShapes
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.ReducedMotionAnimatedVisibility
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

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
  itemSerials: List<ItemSerialEntity> = emptyList(),
  strings: AppStrings = AppLocalization.forLang("en"),
  onSaveVoucherWithLoyalty: ((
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
    redeemedLoyaltyPoints: Long,
  ) -> Unit)? = null,
  editingInvoice: InvoiceWithLines? = null,
  initialPosMode: Boolean = false,
  bankAccounts: List<BankAccountEntity> = emptyList(),
  existingVouchers: List<InvoiceWithLines> = emptyList(),
  partiesWithBalance: List<PartyWithBalance> = emptyList(),
  onSaveVoucherFull: ((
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
    accountId: String,
    sourceVoucherId: String,
    redeemedLoyaltyPoints: Long,
    invoiceDateMs: Long?,
    dueDateMs: Long?,
    shippingAddress: String,
    poNumber: String,
    ewayBillNo: String,
    vehicleNo: String,
    transporterName: String,
    transportDistanceKm: Int,
    chequeStatus: String,
    chequeDateMs: Long?,
    bankName: String,
  ) -> Unit)? = null,
  partyAddresses: List<PartyAddressEntity> = emptyList(),
  itemVariants: List<ItemVariantEntity> = emptyList(),
  itemBatches: List<ItemBatchEntity> = emptyList(),
  onUpdateVoucherFull: ((
    invoiceId: String,
    party: PartyEntity,
    lines: List<InvoiceLineInput>,
    gstInvoice: Boolean,
    invoiceDiscountPaise: Long,
    additionalChargesPaise: Long,
    autoRoundOff: Boolean,
    notes: String,
    tdsRateBps: Int,
    tcsRateBps: Int,
    taxSourceName: String,
    currencyCode: String,
    exchangeRate: Double,
    godownId: String,
    invoiceDateMs: Long?,
    dueDateMs: Long?,
    shippingAddress: String,
    poNumber: String,
    ewayBillNo: String,
    vehicleNo: String,
    transporterName: String,
    transportDistanceKm: Int,
  ) -> Unit)? = null,
  onSaveVoucherWithExtras: ((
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
    accountId: String,
    sourceVoucherId: String,
    redeemedLoyaltyPoints: Long,
    invoiceDateMs: Long?,
    dueDateMs: Long?,
    shippingAddress: String,
    poNumber: String,
    ewayBillNo: String,
    vehicleNo: String,
    transporterName: String,
    transportDistanceKm: Int,
    chequeStatus: String,
    chequeDateMs: Long?,
    bankName: String,
    extraChargesJson: String,
    customColumnsJson: String,
    printThermalAfterSave: Boolean,
  ) -> Unit)? = null,
  onUpdateVoucherWithExtras: ((
    invoiceId: String,
    party: PartyEntity,
    lines: List<InvoiceLineInput>,
    gstInvoice: Boolean,
    invoiceDiscountPaise: Long,
    additionalChargesPaise: Long,
    autoRoundOff: Boolean,
    notes: String,
    tdsRateBps: Int,
    tcsRateBps: Int,
    taxSourceName: String,
    currencyCode: String,
    exchangeRate: Double,
    godownId: String,
    invoiceDateMs: Long?,
    dueDateMs: Long?,
    shippingAddress: String,
    poNumber: String,
    ewayBillNo: String,
    vehicleNo: String,
    transporterName: String,
    transportDistanceKm: Int,
    extraChargesJson: String,
    customColumnsJson: String,
  ) -> Unit)? = null,
  onSaveTermsTemplate: ((com.example.domain.TermsTemplateItem) -> Unit)? = null,
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((com.example.domain.GatedFeature) -> Unit)? = null,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val invExtConfig = remember(business.invoiceSettingsJson) {
    BusinessConfigCodec.parseInvoiceConfig(business.invoiceSettingsJson)
  }
  val editExtConfig = remember(editingInvoice?.invoice?.customColumnsJson) {
    val raw = editingInvoice?.invoice?.customColumnsJson.orEmpty()
    if (raw.isNotBlank()) BusinessConfigCodec.parseInvoiceConfig(raw) else null
  }
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var isPosMode by remember(initialPosMode) { mutableStateOf(initialPosMode) }
  var voucherType by remember(initialVoucherType, editingInvoice) {
    mutableStateOf(
      if (editingInvoice != null) VoucherType.fromCode(editingInvoice.invoice.voucherType)
      else VoucherType.fromCode(initialVoucherType)
    )
  }
  var selectedParty by remember(parties, editingInvoice) {
    mutableStateOf(
      if (editingInvoice != null) {
        parties.firstOrNull { it.id == editingInvoice.invoice.partyId } ?: parties.firstOrNull()
      } else {
        parties.firstOrNull()
      }
    )
  }
  var gstInvoice by remember(business, editingInvoice) {
    mutableStateOf(
      editingInvoice?.invoice?.gstInvoice ?: (business.gstRegistered && business.gstRegType == "REGULAR")
    )
  }
  val lines = remember { mutableStateListOf<InvoiceLineInput>() }

  var discountRupees by remember { mutableStateOf("") }
  var extraChargesRupees by remember { mutableStateOf("") }
  val namedCharges = remember { mutableStateListOf<NamedChargeItem>() }
  var showAddChargeDialog by remember { mutableStateOf(false) }
  var autoRoundOff by remember { mutableStateOf(true) }
  var paidRupees by remember { mutableStateOf("") }
  var posCashTenderedText by remember { mutableStateOf("") }
  var posGridQuery by remember { mutableStateOf("") }
  var paymentMode by remember { mutableStateOf("CASH") }
  var selectedAccountId by remember(bankAccounts) {
    mutableStateOf(bankAccounts.firstOrNull { it.accountType == "CASH" }?.id ?: bankAccounts.firstOrNull()?.id.orEmpty())
  }
  var chequePending by remember { mutableStateOf(true) }
  var chequeDateMs by remember { mutableStateOf<Long?>(null) }
  var chequeBankName by remember { mutableStateOf("") }
  var showChequeDatePicker by remember { mutableStateOf(false) }

  var notes by remember { mutableStateOf("") }
  var redeemLoyalty by remember { mutableStateOf(false) }
  var redeemPtsText by remember { mutableStateOf("") }
  var selectedTaxRule by remember { mutableStateOf<SourceTaxRule?>(null) }
  var currencyCode by remember { mutableStateOf("INR") }
  var selectedGodownId by remember(godowns) {
    mutableStateOf(godowns.firstOrNull { it.isDefault }?.id ?: godowns.firstOrNull()?.id.orEmpty())
  }
  var sourceVoucherId by remember { mutableStateOf("") }

  var invoiceDateMs by remember { mutableStateOf(System.currentTimeMillis()) }
  var dueDateMs by remember { mutableStateOf<Long?>(null) }
  var showInvDatePicker by remember { mutableStateOf(false) }
  var showDueDatePicker by remember { mutableStateOf(false) }

  var showLogisticsCard by remember { mutableStateOf(false) }
  var shippingAddress by remember { mutableStateOf("") }
  var poNumber by remember { mutableStateOf("") }
  var ewayBillNo by remember { mutableStateOf("") }
  var vehicleNo by remember { mutableStateOf("") }
  var transporterName by remember { mutableStateOf("") }
  var transportDistanceKmText by remember { mutableStateOf("") }

  var showPartyPicker by remember { mutableStateOf(false) }
  var showQuickAddParty by remember { mutableStateOf(false) }
  var showAddLineSheet by remember { mutableStateOf(false) }
  var editingLineIndex by remember { mutableStateOf<Int?>(null) }
  var showBarcodeScanner by remember { mutableStateOf(false) }
  var pendingScannedSerialItem by remember { mutableStateOf<Pair<ItemEntity, Long>?>(null) }
  var showDiscardConfirm by remember { mutableStateOf(false) }

  // Optional per-invoice Header, Footer, Signature & Theme customization (Phase 3 & 5)
  var customHeaderEnabled by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.customHeaderEnabled ?: invExtConfig.customHeaderEnabled)
  }
  var customHeaderText by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.customHeaderText ?: invExtConfig.customHeaderText)
  }
  var customHeaderImagePath by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.customHeaderImagePath ?: invExtConfig.customHeaderImagePath)
  }
  var customFooterEnabled by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.customFooterEnabled ?: invExtConfig.customFooterEnabled)
  }
  var customFooterText by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.customFooterText ?: invExtConfig.customFooterText)
  }
  var customFooterImagePath by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.customFooterImagePath ?: invExtConfig.customFooterImagePath)
  }
  var invSignaturePath by remember(editingInvoice?.invoice?.id, business.signaturePath, invExtConfig) {
    val initial = when {
      editExtConfig?.signatureRemoved == true -> ""
      editExtConfig != null && editExtConfig.signatureImagePathOverride.isNotBlank() -> editExtConfig.signatureImagePathOverride
      invExtConfig.signatureImagePathOverride.isNotBlank() -> invExtConfig.signatureImagePathOverride
      else -> business.signaturePath
    }
    mutableStateOf(initial)
  }
  var invSignatureRemoved by remember(editingInvoice?.invoice?.id) {
    mutableStateOf(editExtConfig?.signatureRemoved ?: false)
  }
  var invSignatureMode by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.signatureMode?.ifBlank { invExtConfig.signatureMode } ?: invExtConfig.signatureMode)
  }
  var invTypedSigText by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.typedSignatureText?.ifBlank { invExtConfig.typedSignatureText } ?: invExtConfig.typedSignatureText)
  }
  var invTypedSigStyle by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.typedSignatureStyle?.ifBlank { invExtConfig.typedSignatureStyle } ?: invExtConfig.typedSignatureStyle.ifBlank { "classic_script" })
  }
  var invTypedSigColorHex by remember(editingInvoice?.invoice?.id, invExtConfig) {
    mutableStateOf(editExtConfig?.typedSignatureColorHex?.ifBlank { invExtConfig.typedSignatureColorHex } ?: invExtConfig.typedSignatureColorHex.ifBlank { "#0F172A" })
  }
  var invTermsTemplateId by remember(editingInvoice?.invoice?.id) {
    mutableStateOf(editExtConfig?.termsTemplateId.orEmpty())
  }
  var invTermsText by remember(editingInvoice?.invoice?.id, voucherType, invExtConfig, business.termsAndConditions) {
    val existingSnap = editExtConfig?.termsTextOverride
    mutableStateOf(
      if (!existingSnap.isNullOrBlank()) existingSnap
      else BusinessConfigCodec.resolveDefaultTermsText(business.termsAndConditions, invExtConfig, voucherType.code)
    )
  }
  var invThemeId by remember(editingInvoice?.invoice?.id, business.selectedThemeId) {
    mutableStateOf(editExtConfig?.themeIdOverride?.ifBlank { business.selectedThemeId } ?: business.selectedThemeId)
  }
  var invColorHex by remember(editingInvoice?.invoice?.id, business.themeColorHex) {
    mutableStateOf(editExtConfig?.themeColorHexOverride?.ifBlank { business.themeColorHex } ?: business.themeColorHex)
  }
  var showThemePreviewSheet by remember { mutableStateOf(false) }
  var showInvSignaturePad by remember { mutableStateOf(false) }

  // Pre-fill when editing an existing voucher (M-E04)
  LaunchedEffect(editingInvoice?.invoice?.id) {
    val src = editingInvoice ?: return@LaunchedEffect
    val inv = src.invoice
    voucherType = VoucherType.fromCode(inv.voucherType)
    selectedParty = parties.firstOrNull { it.id == inv.partyId }
    gstInvoice = inv.gstInvoice
    lines.clear()
    lines.addAll(
      src.lines.map { l ->
        InvoiceLineInput(
          itemId = l.itemId,
          name = l.name,
          hsnSac = l.hsnSac,
          unit = l.unit,
          qtyMilli = l.qtyMilli,
          ratePaise = l.ratePaise,
          discountPaise = l.discountPaise,
          taxRateBps = l.taxRateBps,
          taxInclusive = false,
          freeQtyMilli = l.freeQtyMilli,
          batchNo = l.batchNo,
          serialNumbersJson = l.serialNumbersJson,
          godownId = l.godownId,
          variantId = l.variantId,
          customColumnsJson = l.customColumnsJson,
        )
      }
    )
    val lineDisc = src.lines.sumOf { it.discountPaise }
    val invDiscOnly = (inv.discountPaise - lineDisc).coerceAtLeast(0L)
    discountRupees = if (invDiscOnly > 0L) GstCalculator.paiseToPlainRupees(invDiscOnly) else ""
    namedCharges.clear()
    namedCharges.addAll(BusinessConfigCodec.parseExtraCharges(inv.extraChargesJson))
    extraChargesRupees = if (inv.additionalChargesPaise > 0L) GstCalculator.paiseToPlainRupees(inv.additionalChargesPaise) else ""
    notes = inv.notes
    currencyCode = inv.currencyCode.ifBlank { "INR" }
    selectedGodownId = inv.godownId.ifBlank { selectedGodownId }
    sourceVoucherId = inv.sourceVoucherId
    invoiceDateMs = inv.invoiceDateMs
    dueDateMs = inv.dueDateMs
    shippingAddress = inv.shippingAddress
    poNumber = inv.poNumber
    ewayBillNo = inv.ewayBillNo
    vehicleNo = inv.vehicleNo
    transporterName = inv.transporterName
    transportDistanceKmText = if (inv.transportDistanceKm > 0) inv.transportDistanceKm.toString() else ""
    if (inv.shippingAddress.isNotBlank() || inv.poNumber.isNotBlank() || inv.ewayBillNo.isNotBlank()) {
      showLogisticsCard = true
    }
    if (inv.taxSourceName.isNotBlank()) {
      selectedTaxRule = PreSeededTaxRules.all.firstOrNull { it.name == inv.taxSourceName }
    }
  }

  LaunchedEffect(initialDraft) {
    if (initialDraft != null && editingInvoice == null) {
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

  LaunchedEffect(selectedParty?.id, partyAddresses) {
    if (editingInvoice == null) {
      val defAddr =
        partyAddresses
          .firstOrNull { it.partyId == selectedParty?.id && it.isDefault }
          ?.let { listOf(it.addressLine, it.city, it.pincode).filter { s -> s.isNotBlank() }.joinToString(", ") }
          .orEmpty()
      val ship = defAddr.ifBlank { selectedParty?.shippingAddress.orEmpty() }.ifBlank { selectedParty?.billingAddress.orEmpty() }
      shippingAddress = ship
      val days = selectedParty?.creditPeriodDays ?: 15
      if (days > 0) {
        dueDateMs = invoiceDateMs + days.toLong() * 86_400_000L
      }
    }
  }

  val isDirty = lines.isNotEmpty() || notes.isNotBlank() || discountRupees.isNotBlank()
  BackHandler {
    if (isDirty) showDiscardConfirm = true else onBack()
  }

  val partyStateCode = selectedParty?.stateCode ?: business.stateCode
  val tdsRateBps = if (selectedTaxRule?.taxType == "TDS") selectedTaxRule?.rateBps ?: 0 else 0
  val tcsRateBps = if (selectedTaxRule?.taxType == "TCS") selectedTaxRule?.rateBps ?: 0 else 0
  val isOutwardVoucher =
    voucherType != VoucherType.PURCHASE &&
      voucherType != VoucherType.PURCHASE_ORDER &&
      voucherType != VoucherType.DEBIT_NOTE
  val isGstBlockedByRegMode = isOutwardVoucher && business.gstRegType != "REGULAR"
  val effectiveGstFlag = gstInvoice && voucherType.isGstDocument && !isGstBlockedByRegMode

  val fxRate = fxRates[currencyCode] ?: SupportedCurrencies.find(currencyCode).defaultInrRate
  val fxMicros = (fxRate * 1_000_000.0).roundToLong().coerceAtLeast(1L)

  val preLoyaltyCalculation =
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

  val availableLoyaltyPts = selectedParty?.loyaltyPoints ?: 0L
  val canRedeemLoyalty =
    editingInvoice == null && business.loyaltyEnabled && voucherType == VoucherType.SALES_INVOICE && availableLoyaltyPts > 0L
  val redeemedLoyaltyPts =
    if (canRedeemLoyalty && redeemLoyalty) {
      val requested = redeemPtsText.toLongOrNull() ?: 0L
      val maxByBill = (preLoyaltyCalculation.grandTotalPaise / 100L).coerceAtLeast(0L)
      requested.coerceIn(0L, minOf(availableLoyaltyPts, maxByBill))
    } else 0L

  val calculation =
    remember(
      preLoyaltyCalculation,
      redeemedLoyaltyPts,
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
      if (redeemedLoyaltyPts > 0L) {
        GstCalculator.calculateInvoice(
          lines = lines.toList(),
          businessStateCode = business.stateCode,
          partyStateCode = partyStateCode,
          gstInvoice = effectiveGstFlag,
          invoiceDiscountPaise = GstCalculator.parseRupeesToPaise(discountRupees) + (redeemedLoyaltyPts * 100L),
          additionalChargesPaise = GstCalculator.parseRupeesToPaise(extraChargesRupees),
          autoRoundOff = autoRoundOff,
          tdsRateBps = tdsRateBps,
          tcsRateBps = tcsRateBps,
        )
      } else {
        preLoyaltyCalculation
      }
    }

  val inrTotalPaise =
    if (currencyCode == "INR") calculation.grandTotalPaise
    else GstCalculator.foreignMinorToInrPaise(calculation.grandTotalPaise, fxMicros)

  LaunchedEffect(isPosMode, inrTotalPaise) {
    if (isPosMode && editingInvoice == null && lines.isNotEmpty()) {
      paidRupees = GstCalculator.paiseToPlainRupees(inrTotalPaise)
    }
  }

  val partyCreditLimit = selectedParty?.creditLimitPaise ?: 0L
  val currentPartyOutstanding =
    partiesWithBalance.firstOrNull { it.party.id == selectedParty?.id }?.balancePaise
      ?: selectedParty?.openingBalancePaise
      ?: 0L
  val creditLimitExceeded =
    editingInvoice == null &&
      isOutwardVoucher &&
      voucherType.partyBalanceSign > 0 &&
      partyCreditLimit > 0L &&
      (currentPartyOutstanding + inrTotalPaise) > partyCreditLimit

  val nextInvNum =
    if (editingInvoice != null) {
      editingInvoice.invoice.invoiceNumber
    } else if (voucherType == VoucherType.SALES_INVOICE) {
      "${business.invoicePrefix}${business.nextInvoiceNumber.toString().padStart(4, '0')}"
    } else {
      "${voucherType.defaultPrefix}AUTO"
    }
  val canSaveVoucher = selectedParty != null && lines.isNotEmpty()
  val saveDisabledHint =
    when {
      selectedParty == null -> "Select or create a party to continue"
      lines.isEmpty() -> "Add at least 1 item line to save"
      else -> null
    }
  val curSymFooter = SupportedCurrencies.find(currencyCode).symbol

  fun performSaveVoucher(printThermalAfterSave: Boolean = false) {
    val party = selectedParty ?: return
    // Normalize foreign currency inputs to INR paise for consistent accounting (B-09)
    val normalizedLines =
      if (currencyCode == "INR") lines.toList()
      else lines.map { l ->
        l.copy(
          ratePaise = GstCalculator.foreignMinorToInrPaise(l.ratePaise, fxMicros),
          discountPaise = GstCalculator.foreignMinorToInrPaise(l.discountPaise, fxMicros),
        )
      }
    val invDiscInr =
      if (currencyCode == "INR") GstCalculator.parseRupeesToPaise(discountRupees)
      else GstCalculator.foreignMinorToInrPaise(GstCalculator.parseRupeesToPaise(discountRupees), fxMicros)
    val extraInr =
      if (currencyCode == "INR") GstCalculator.parseRupeesToPaise(extraChargesRupees)
      else GstCalculator.foreignMinorToInrPaise(GstCalculator.parseRupeesToPaise(extraChargesRupees), fxMicros)
    val distKm = transportDistanceKmText.toIntOrNull() ?: 0
    val encodedExtraJson = BusinessConfigCodec.encodeExtraCharges(namedCharges)
    val perInvoiceConfig = InvoiceExtendedConfig(
      customColumnHeaders = invExtConfig.customColumnHeaders,
      invoiceCopyLabel = invExtConfig.invoiceCopyLabel,
      posAutoPrint = invExtConfig.posAutoPrint,
      useAppLanguageOnPdf = invExtConfig.useAppLanguageOnPdf,
      customHeaderEnabled = customHeaderEnabled,
      customHeaderText = customHeaderText,
      customHeaderImagePath = customHeaderImagePath,
      customFooterEnabled = customFooterEnabled,
      customFooterText = customFooterText,
      customFooterImagePath = customFooterImagePath,
      signatureImagePathOverride = if (!invSignatureRemoved && invSignaturePath != business.signaturePath) invSignaturePath else "",
      signatureRemoved = invSignatureRemoved,
      signatureMode = if (!invSignatureRemoved) invSignatureMode else "",
      typedSignatureText = if (!invSignatureRemoved) invTypedSigText else "",
      typedSignatureStyle = if (!invSignatureRemoved) invTypedSigStyle else "",
      typedSignatureColorHex = if (!invSignatureRemoved) invTypedSigColorHex else "",
      themeIdOverride = if (invThemeId != business.selectedThemeId) invThemeId else "",
      themeColorHexOverride = if (invColorHex != business.themeColorHex) invColorHex else "",
      termsTemplateId = invTermsTemplateId,
      termsTextOverride = invTermsText.trim(),
    )
    val hasPerInvOverrides =
      invExtConfig.customColumnHeaders.isNotEmpty() ||
        customHeaderEnabled ||
        customFooterEnabled ||
        invSignatureRemoved ||
        perInvoiceConfig.signatureImagePathOverride.isNotBlank() ||
        invSignatureMode != invExtConfig.signatureMode ||
        invTypedSigText != invExtConfig.typedSignatureText ||
        invTypedSigStyle != invExtConfig.typedSignatureStyle.ifBlank { "classic_script" } ||
        perInvoiceConfig.themeIdOverride.isNotBlank() ||
        perInvoiceConfig.themeColorHexOverride.isNotBlank() ||
        perInvoiceConfig.termsTextOverride.isNotBlank()
    val encodedColsJson =
      if (!hasPerInvOverrides) ""
      else BusinessConfigCodec.encodeInvoiceConfig(perInvoiceConfig)

    if (editingInvoice != null && onUpdateVoucherWithExtras != null) {
      onUpdateVoucherWithExtras(
        editingInvoice.invoice.id,
        party,
        normalizedLines,
        effectiveGstFlag,
        invDiscInr,
        extraInr,
        autoRoundOff,
        notes,
        tdsRateBps,
        tcsRateBps,
        selectedTaxRule?.name.orEmpty(),
        currencyCode,
        fxRate,
        selectedGodownId,
        invoiceDateMs,
        dueDateMs,
        shippingAddress,
        poNumber,
        ewayBillNo,
        vehicleNo,
        transporterName,
        distKm,
        encodedExtraJson,
        encodedColsJson,
      )
      return
    }
    if (editingInvoice != null && onUpdateVoucherFull != null) {
      onUpdateVoucherFull(
        editingInvoice.invoice.id,
        party,
        normalizedLines,
        effectiveGstFlag,
        invDiscInr,
        extraInr,
        autoRoundOff,
        notes,
        tdsRateBps,
        tcsRateBps,
        selectedTaxRule?.name.orEmpty(),
        currencyCode,
        fxRate,
        selectedGodownId,
        invoiceDateMs,
        dueDateMs,
        shippingAddress,
        poNumber,
        ewayBillNo,
        vehicleNo,
        transporterName,
        distKm,
      )
      return
    }

    val paidInr = if (voucherType.partyBalanceSign == 0) 0L else GstCalculator.parseRupeesToPaise(paidRupees)
    val extHandler = onSaveVoucherWithExtras
    val fullHandler = onSaveVoucherFull
    val loyaltyHandler = onSaveVoucherWithLoyalty
    val handler = onSaveVoucher
    if (extHandler != null) {
      extHandler(
        voucherType.code,
        party,
        normalizedLines,
        effectiveGstFlag,
        invDiscInr,
        extraInr,
        autoRoundOff,
        paidInr,
        paymentMode,
        notes,
        tdsRateBps,
        tcsRateBps,
        selectedTaxRule?.name.orEmpty(),
        currencyCode,
        fxRate,
        selectedGodownId,
        selectedAccountId,
        sourceVoucherId,
        redeemedLoyaltyPts,
        invoiceDateMs,
        dueDateMs,
        shippingAddress,
        poNumber,
        ewayBillNo,
        vehicleNo,
        transporterName,
        distKm,
        if (paymentMode == "CHEQUE" && chequePending) "PENDING" else "CLEARED",
        if (paymentMode == "CHEQUE") chequeDateMs else null,
        if (paymentMode == "CHEQUE") chequeBankName else "",
        encodedExtraJson,
        encodedColsJson,
        printThermalAfterSave,
      )
    } else if (fullHandler != null) {
      fullHandler(
        voucherType.code,
        party,
        normalizedLines,
        effectiveGstFlag,
        invDiscInr,
        extraInr,
        autoRoundOff,
        paidInr,
        paymentMode,
        notes,
        tdsRateBps,
        tcsRateBps,
        selectedTaxRule?.name.orEmpty(),
        currencyCode,
        fxRate,
        selectedGodownId,
        selectedAccountId,
        sourceVoucherId,
        redeemedLoyaltyPts,
        invoiceDateMs,
        dueDateMs,
        shippingAddress,
        poNumber,
        ewayBillNo,
        vehicleNo,
        transporterName,
        distKm,
        if (paymentMode == "CHEQUE" && chequePending) "PENDING" else "CLEARED",
        if (paymentMode == "CHEQUE") chequeDateMs else null,
        if (paymentMode == "CHEQUE") chequeBankName else "",
      )
    } else if (loyaltyHandler != null) {
      loyaltyHandler(
        voucherType.code,
        party,
        normalizedLines,
        effectiveGstFlag,
        invDiscInr,
        extraInr,
        autoRoundOff,
        paidInr,
        paymentMode,
        notes,
        tdsRateBps,
        tcsRateBps,
        selectedTaxRule?.name.orEmpty(),
        currencyCode,
        fxRate,
        selectedGodownId,
        redeemedLoyaltyPts,
      )
    } else if (handler != null) {
      handler(
        voucherType.code,
        party,
        normalizedLines,
        effectiveGstFlag,
        invDiscInr + (redeemedLoyaltyPts * 100L),
        extraInr,
        autoRoundOff,
        paidInr,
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
        normalizedLines,
        effectiveGstFlag,
        invDiscInr + (redeemedLoyaltyPts * 100L),
        extraInr,
        autoRoundOff,
        paidInr,
        paymentMode,
        notes,
      )
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            if (editingInvoice != null) "Edit ${voucherType.shortLabel} • $nextInvNum"
            else if (isPosMode) "${strings.posCounterLabel} • $nextInvNum"
            else "New ${voucherType.shortLabel} • $nextInvNum"
          )
        },
        navigationIcon = {
          IconButton(
            onClick = { if (isDirty) showDiscardConfirm = true else onBack() },
            modifier = Modifier.testTag("create_invoice_back"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (editingInvoice == null) {
            FilterChip(
              selected = isPosMode,
              onClick = {
                isPosMode = !isPosMode
                if (isPosMode) {
                  voucherType = VoucherType.SALES_INVOICE
                  paymentMode = "CASH"
                }
              },
              label = { Text("POS") },
              leadingIcon = { Icon(Icons.Filled.PointOfSale, contentDescription = "POS Mode") },
              modifier = Modifier.padding(end = 8.dp).testTag("toggle_pos_mode_chip"),
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          HorizontalDivider()
          ReducedMotionAnimatedVisibility(visible = saveDisabledHint != null) {
            saveDisabledHint?.let { hint ->
              Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("create_invoice_disabled_hint"),
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "${lines.size} ${if (lines.size == 1) "item" else "items"} • Grand Total",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                GstCalculator.formatCurrency(calculation.grandTotalPaise, curSymFooter),
                style = TabularMoneyMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            if (isPosMode && editingInvoice == null && onSaveVoucherWithExtras != null) {
              OutlinedButton(
                onClick = { performSaveVoucher(printThermalAfterSave = true) },
                enabled = canSaveVoucher,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(50.dp).testTag("save_print_pos_button"),
              ) {
                Icon(Icons.Filled.Print, contentDescription = null)
                Spacer(Modifier.widthIn(min = 4.dp))
                Text("Save & Print")
              }
            }
            Button(
              onClick = { performSaveVoucher(printThermalAfterSave = false) },
              enabled = canSaveVoucher,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(50.dp).testTag("save_invoice_button"),
            ) {
              Text(
                if (editingInvoice != null) "Update ${voucherType.shortLabel}" else "Save ${voucherType.shortLabel}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              )
            }
          }
        }
      }
    },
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
        if (editingInvoice == null) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            VoucherType.entries.forEach { vt ->
              FilterChip(
                selected = voucherType == vt,
                onClick = { voucherType = vt },
                label = { Text(vt.shortLabel) },
                modifier = Modifier.testTag("voucher_type_${vt.code}"),
              )
            }
          }
        }

        // Invoice Date & Due Date Strip
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { showInvDatePicker = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("invoice_date_btn"),
          ) {
            Icon(Icons.Filled.CalendarToday, contentDescription = null)
            Spacer(modifier = Modifier.padding(3.dp))
            Text("Date: ${dateFmt.format(Date(invoiceDateMs))}")
          }
          if (voucherType.partyBalanceSign != 0) {
            OutlinedButton(
              onClick = { showDueDatePicker = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("invoice_due_date_btn"),
            ) {
              Text(
                "${strings.dueDateLabel}: ${dueDateMs?.let { dateFmt.format(Date(it)) } ?: "Set"}"
              )
            }
          }
        }

        // Party & GST Type Card
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = KarobarShapes.FeatureCard,
          border = BorderStroke(
            1.dp,
            if (selectedParty == null) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
          ),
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
                shape = KarobarShapes.Card,
                colors = if (selectedParty == null) {
                  ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                  )
                } else {
                  ButtonDefaults.outlinedButtonColors()
                },
                modifier = Modifier.weight(1f).testTag("select_party_button"),
              ) {
                Text(
                  selectedParty?.name ?: "Select Party",
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = { showQuickAddParty = true },
                shape = KarobarShapes.Card,
                modifier = Modifier.testTag("quick_new_party_in_bill"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = "New Party")
                Text("New")
              }
            }

            if (editingInvoice == null && voucherType == VoucherType.SALES_INVOICE) {
              OutlinedButton(
                onClick = {
                  val walkIn =
                    parties.firstOrNull {
                      it.name.equals("Cash Customer", true) || it.name.equals("Walk-in Customer", true)
                    }
                  if (walkIn != null) {
                    selectedParty = walkIn
                    paymentMode = "CASH"
                    paidRupees = GstCalculator.paiseToPlainRupees(inrTotalPaise)
                    onShowMessage("Walk-in Cash Sale selected")
                  } else {
                    onQuickCreateParty(
                      "Cash Customer",
                      "CUSTOMER",
                      "",
                      "",
                      "",
                      business.stateCode,
                      "",
                      0L,
                      0L,
                    ) { created ->
                      selectedParty = created
                      paymentMode = "CASH"
                      paidRupees = GstCalculator.paiseToPlainRupees(inrTotalPaise)
                    }
                  }
                },
                shape = KarobarShapes.Card,
                modifier = Modifier.fillMaxWidth().testTag("cash_sale_walkin_btn"),
              ) {
                Text(strings.cashSaleLabel)
              }
            }

            selectedParty?.let { p ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                PartyAvatarBadge(name = p.name, size = 26.dp)
                Text(
                  text =
                    "${p.stateName} (${p.stateCode})${if (p.gstin.isNotBlank()) " • GSTIN: ${p.gstin}" else ""}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            if (creditLimitExceeded) {
              Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("credit_limit_warning_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    Icons.Filled.WarningAmber,
                    contentDescription = "Credit limit warning",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                  )
                  Text(
                    "Credit limit warning: Projected due (${GstCalculator.formatInr(currentPartyOutstanding + inrTotalPaise)}) exceeds limit (${GstCalculator.formatInr(partyCreditLimit)}).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }

            if (voucherType == VoucherType.CREDIT_NOTE || voucherType == VoucherType.DEBIT_NOTE) {
              val targetSrcType =
                if (voucherType == VoucherType.CREDIT_NOTE) VoucherType.SALES_INVOICE.code
                else VoucherType.PURCHASE.code
              val matchingDocs =
                existingVouchers.filter {
                  !it.invoice.deleted &&
                    it.invoice.status != "CANCELLED" &&
                    it.invoice.voucherType == targetSrcType &&
                    (selectedParty == null || it.invoice.partyId == selectedParty?.id)
                }
              if (matchingDocs.isNotEmpty()) {
                Text("Link Original Bill (Optional)", style = MaterialTheme.typography.labelMedium)
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  FilterChip(
                    selected = sourceVoucherId.isBlank(),
                    onClick = { sourceVoucherId = "" },
                    label = { Text("Unlinked") },
                  )
                  matchingDocs.take(15).forEach { doc ->
                    FilterChip(
                      selected = sourceVoucherId == doc.invoice.id,
                      onClick = { sourceVoucherId = doc.invoice.id },
                      label = { Text("${doc.invoice.invoiceNumber} (${GstCalculator.formatInr(doc.invoice.grandTotalPaise)})") },
                    )
                  }
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                if (business.gstRegType == "COMPOSITION") "Bill of Supply (Composition)"
                else "GST Tax Invoice",
                style = MaterialTheme.typography.bodyMedium,
              )
              Switch(
                checked = if (isGstBlockedByRegMode) false else gstInvoice,
                enabled = !isGstBlockedByRegMode,
                onCheckedChange = { gstInvoice = it },
                modifier = Modifier.testTag("bill_gst_toggle"),
              )
            }
            if (isGstBlockedByRegMode) {
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(10.dp),
              ) {
                Text(
                  text =
                    if (business.gstRegType == "COMPOSITION") strings.compositionSupplyNotice
                    else strings.unregisteredSupplyNotice,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                )
              }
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
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "Items (${lines.size})",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                  onClick = { showBarcodeScanner = true },
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan Barcode")
                }
                Button(
                  onClick = {
                    editingLineIndex = null
                    showAddLineSheet = true
                  },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("add_line_item_button"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null)
                  Text("Add Item")
                }
              }
            }

            if (isPosMode && items.isNotEmpty()) {
              Text("POS Retail Counter Grid (Tap to +1 Qty)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              OutlinedTextField(
                value = posGridQuery,
                onValueChange = { posGridQuery = it },
                placeholder = { Text("Search POS item or SKU...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("pos_grid_search_input"),
              )
              val posFiltered =
                remember(items, posGridQuery) {
                  val q = posGridQuery.trim()
                  if (q.isEmpty()) items.take(12)
                  else items.filter { it.name.contains(q, ignoreCase = true) || it.sku.contains(q, ignoreCase = true) || it.barcodeValue.contains(q, ignoreCase = true) }.take(12)
                }
              Column(
                modifier = Modifier.fillMaxWidth().testTag("pos_retail_grid"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                posFiltered.chunked(2).forEach { pair ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    pair.forEach { cat ->
                      val inCartQtyMilli = lines.filter { it.itemId == cat.id }.sumOf { it.qtyMilli }
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                          1.dp,
                          if (inCartQtyMilli > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        color = if (inCartQtyMilli > 0L) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier =
                          Modifier.weight(1f)
                            .clickable {
                              val existingIdx = lines.indexOfFirst { it.itemId == cat.id && it.variantId.isBlank() }
                              if (existingIdx >= 0) {
                                val old = lines[existingIdx]
                                val newQty = old.qtyMilli + 1000L
                                val tierRate =
                                  if (cat.wholesalePricePaise > 0L && cat.wholesaleMinQtyMilli > 0L && newQty >= cat.wholesaleMinQtyMilli) {
                                    cat.wholesalePricePaise
                                  } else old.ratePaise
                                lines[existingIdx] = old.copy(qtyMilli = newQty, ratePaise = tierRate)
                              } else {
                                val customRate =
                                  partyItemPrices.firstOrNull { it.partyId == selectedParty?.id && it.itemId == cat.id }?.customPricePaise
                                val rate =
                                  customRate
                                    ?: if (cat.wholesalePricePaise > 0L && cat.wholesaleMinQtyMilli in 1L..1000L) cat.wholesalePricePaise
                                    else cat.salePricePaise
                                lines.add(
                                  InvoiceLineInput(
                                    itemId = cat.id,
                                    name = cat.name,
                                    hsnSac = cat.hsnSac,
                                    unit = cat.unit,
                                    qtyMilli = 1000L,
                                    ratePaise = rate,
                                    discountPaise = 0L,
                                    taxRateBps = cat.taxRateBps,
                                    taxInclusive = cat.taxInclusive,
                                    cessRateBps = cat.cessRateBps,
                                    batchNo = cat.batchNo,
                                    godownId = selectedGodownId,
                                  )
                                )
                              }
                            }
                            .testTag("pos_quick_item_${cat.name}"),
                      ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(cat.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (inCartQtyMilli > 0L) {
                              Text("×${GstCalculator.formatQty(inCartQtyMilli)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                            }
                          }
                          Text(
                            "${GstCalculator.formatInr(cat.salePricePaise)} • Stock ${GstCalculator.formatQty(cat.stockQtyMilli)} ${cat.unit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }
                    if (pair.size == 1) {
                      Spacer(modifier = Modifier.weight(1f))
                    }
                  }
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
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .clickable {
                        editingLineIndex = idx
                        showAddLineSheet = true
                      }
                      .padding(vertical = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(computed.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${GstCalculator.formatQty(computed.qtyMilli)} ${computed.unit}${if (computed.freeQtyMilli > 0L) " (+${GstCalculator.formatQty(computed.freeQtyMilli)} free)" else ""} × ${GstCalculator.formatCurrency(computed.ratePaise, SupportedCurrencies.find(currencyCode).symbol)} • GST ${GstCalculator.formatTaxRate(computed.taxRateBps)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val serialStr = lines.getOrNull(idx)?.serialNumbersJson.orEmpty()
                    if (serialStr.isNotBlank()) {
                      Text(
                        "SN/IMEI: $serialStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      GstCalculator.formatCurrency(computed.totalPaise, SupportedCurrencies.find(currencyCode).symbol),
                      style = TabularMoneyMedium,
                    )
                    IconButton(onClick = {
                      editingLineIndex = idx
                      showAddLineSheet = true
                    }) {
                      Icon(Icons.Filled.Edit, contentDescription = "Edit ${computed.name}")
                    }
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
                label = { Text("Bill Discount (${SupportedCurrencies.find(currencyCode).symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = extraChargesRupees,
                onValueChange = { extraChargesRupees = it },
                label = { Text("Shipping / Extra (${SupportedCurrencies.find(currencyCode).symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              namedCharges.forEachIndexed { idx, ch ->
                FilterChip(
                  selected = true,
                  onClick = {
                    namedCharges.removeAt(idx)
                    extraChargesRupees =
                      if (namedCharges.isEmpty()) ""
                      else GstCalculator.paiseToPlainRupees(namedCharges.sumOf { it.amountPaise })
                  },
                  label = { Text("${ch.name}: ${GstCalculator.formatInr(ch.amountPaise)} ✕") },
                )
              }
              OutlinedButton(onClick = { showAddChargeDialog = true }) {
                Text("+ Named Charge")
              }
            }

            if (canRedeemLoyalty) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(strings.redeemLoyaltyPoints, style = MaterialTheme.typography.bodyMedium)
                  Text(
                    "Available: $availableLoyaltyPts pts (1 pt = ₹1 discount)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Switch(
                  checked = redeemLoyalty,
                  onCheckedChange = { checked ->
                    redeemLoyalty = checked
                    if (checked && redeemPtsText.isBlank()) {
                      val maxPts = minOf(availableLoyaltyPts, (preLoyaltyCalculation.grandTotalPaise / 100L).coerceAtLeast(0L))
                      redeemPtsText = maxPts.toString()
                    }
                  },
                  modifier = Modifier.testTag("redeem_loyalty_switch"),
                )
              }
              if (redeemLoyalty) {
                OutlinedTextField(
                  value = redeemPtsText,
                  onValueChange = { raw -> redeemPtsText = raw.filter { it.isDigit() } },
                  label = { Text("Points to Redeem (Max $availableLoyaltyPts)") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("redeem_loyalty_pts_input"),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "Auto Round-Off to Nearest ₹1",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Switch(checked = autoRoundOff, onCheckedChange = { autoRoundOff = it })
            }

            if (editingInvoice == null && voucherType.partyBalanceSign != 0) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = paidRupees,
                  onValueChange = { paidRupees = it },
                  label = { Text("Amount Paid in INR (₹)") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("invoice_paid_amount_input"),
                )
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                OutlinedButton(
                  onClick = {
                    paidRupees = GstCalculator.paiseToPlainRupees(inrTotalPaise)
                  },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.testTag("mark_full_paid_btn"),
                ) {
                  Text("Full Paid")
                }
              }

              if (isPosMode && paymentMode == "CASH") {
                val tenderedPaise = GstCalculator.parseRupeesToPaise(posCashTenderedText)
                val changePaise = (tenderedPaise - inrTotalPaise).coerceAtLeast(0L)
                val shortPaise = (inrTotalPaise - tenderedPaise).coerceAtLeast(0L)
                Surface(
                  color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().testTag("pos_cash_tender_card"),
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    OutlinedTextField(
                      value = posCashTenderedText,
                      onValueChange = { raw ->
                        posCashTenderedText = raw
                        val parsed = GstCalculator.parseRupeesToPaise(raw)
                        if (parsed > 0L) {
                          paidRupees = GstCalculator.paiseToPlainRupees(minOf(parsed, inrTotalPaise))
                        }
                      },
                      label = { Text(strings.posCashTenderLabel + " (₹)") },
                      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                      singleLine = true,
                      modifier = Modifier.weight(1f).testTag("pos_cash_tender_input"),
                    )
                    Column(horizontalAlignment = Alignment.End) {
                      Text(
                        if (tenderedPaise >= inrTotalPaise && inrTotalPaise > 0L) strings.posChangeLabel else "Balance Due",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                      )
                      Text(
                        GstCalculator.formatInr(if (tenderedPaise >= inrTotalPaise) changePaise else shortPaise),
                        style = TabularMoneyMedium,
                        color = if (tenderedPaise >= inrTotalPaise) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("pos_return_change_text"),
                      )
                    }
                  }
                }
              }

              Text("Payment Mode", style = MaterialTheme.typography.labelMedium)
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf("CASH", "UPI", "BANK", "CHEQUE", "CARD").forEach { mode ->
                  FilterChip(
                    selected = paymentMode == mode,
                    onClick = {
                      paymentMode = mode
                      if (mode == "CASH") {
                        bankAccounts.firstOrNull { it.accountType == "CASH" }?.let { selectedAccountId = it.id }
                      } else {
                        bankAccounts.firstOrNull { it.accountType != "CASH" }?.let { selectedAccountId = it.id }
                      }
                    },
                    label = { Text(mode) },
                    modifier = Modifier.testTag("bill_pay_mode_$mode"),
                  )
                }
              }

              if (bankAccounts.isNotEmpty() && GstCalculator.parseRupeesToPaise(paidRupees) > 0L) {
                Text("Deposit / Pay Account", style = MaterialTheme.typography.labelMedium)
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  bankAccounts.forEach { acc ->
                    FilterChip(
                      selected = selectedAccountId == acc.id,
                      onClick = { selectedAccountId = acc.id },
                      label = { Text(acc.aliasName) },
                    )
                  }
                }
              }

              if (paymentMode == "CHEQUE") {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    "Mark as Post-Dated (PDC Pending)",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Switch(checked = chequePending, onCheckedChange = { chequePending = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { showChequeDatePicker = true },
                    modifier = Modifier.weight(1f),
                  ) {
                    Text(chequeDateMs?.let { "Chq: ${dateFmt.format(Date(it))}" } ?: "Cheque Date")
                  }
                  OutlinedTextField(
                    value = chequeBankName,
                    onValueChange = { chequeBankName = it },
                    label = { Text("Drawee Bank") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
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

        // Shipping, PO & E-Way Bill Collapsible Card (M-E05)
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = KarobarShapes.FeatureCard,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val hasLogisticsData =
              shippingAddress.isNotBlank() || poNumber.isNotBlank() || ewayBillNo.isNotBlank() || vehicleNo.isNotBlank()
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { showLogisticsCard = !showLogisticsCard },
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                  "Shipping, PO & ${strings.ewayBillLabel}",
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!showLogisticsCard && hasLogisticsData) {
                  StatusPill(
                    text = if (ewayBillNo.isNotBlank()) "E-Way Set" else "Filled",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
                Icon(
                  if (showLogisticsCard) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                  contentDescription = "Toggle Shipping and E-Way details",
                )
              }
            }
            ReducedMotionAnimatedVisibility(visible = showLogisticsCard) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              val savedAddrs =
                remember(partyAddresses, selectedParty?.id) {
                  partyAddresses.filter { it.partyId == selectedParty?.id }
                }
              if (savedAddrs.isNotEmpty()) {
                Text(
                  "Saved Delivery Addresses",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  savedAddrs.forEach { addr ->
                    val formatted = listOf(addr.addressLine, addr.city, addr.pincode).filter { it.isNotBlank() }.joinToString(", ")
                    FilterChip(
                      selected = shippingAddress == formatted,
                      onClick = { shippingAddress = formatted },
                      label = { Text(addr.label.ifBlank { addr.city.ifBlank { "Address" } }) },
                    )
                  }
                }
              }
              OutlinedTextField(
                value = shippingAddress,
                onValueChange = { shippingAddress = it },
                label = { Text("Shipping Address") },
                modifier = Modifier.fillMaxWidth(),
              )
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                  value = poNumber,
                  onValueChange = { poNumber = it },
                  label = { Text("Buyer PO #") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                  value = ewayBillNo,
                  onValueChange = { ewayBillNo = it },
                  label = { Text("E-Way Bill No.") },
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("eway_bill_input"),
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                  value = vehicleNo,
                  onValueChange = { vehicleNo = it.uppercase() },
                  label = { Text("Vehicle No.") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                  value = transportDistanceKmText,
                  onValueChange = { t -> transportDistanceKmText = t.filter { it.isDigit() } },
                  label = { Text("Dist (km)") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  singleLine = true,
                  modifier = Modifier.weight(0.7f),
                )
              }
              OutlinedTextField(
                value = transporterName,
                onValueChange = { transporterName = it },
                label = { Text("Transporter Name / ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              }
            }
          }
        }

        val gstComplianceWarnings =
          buildList {
            if (gstInvoice && calculation.lines.any { it.hsnSac.isBlank() }) {
              add("HSN/SAC missing on items — mandatory on GST Tax Invoices (4-digit up to ₹5Cr turnover, 6-digit above ₹5Cr).")
            }
            if (gstInvoice && calculation.lines.any { it.hsnSac.isNotBlank() && it.hsnSac.length < 4 }) {
              add("Some HSN/SAC codes have fewer than 4 digits — verify before GSTR-1 export.")
            }
            if (voucherType == VoucherType.SALES_INVOICE && inrTotalPaise >= 5_000_000L && ewayBillNo.isBlank()) {
              add("Invoice value ≥ ₹50,000: E-Way Bill number may be required for goods movement.")
            }
            val partyGstin = selectedParty?.gstin.orEmpty()
            if (gstInvoice && partyGstin.isNotBlank() && partyGstin.length != 15) {
              add("Customer GSTIN '$partyGstin' is not 15 characters.")
            }
          }
        if (gstComplianceWarnings.isNotEmpty() && lines.isNotEmpty()) {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("gst_compliance_warnings_card"),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(strings.gstWarningsLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
              }
              gstComplianceWarnings.forEach { warn ->
                Text("• $warn", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
              }
            }
          }
        }

        // Live Tax & Grand Total Summary Card
        val curSym = SupportedCurrencies.find(currencyCode).symbol
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SummaryLine("Taxable Subtotal", GstCalculator.formatCurrency(calculation.subtotalPaise, curSym))
            if (calculation.cgstPaise > 0L) {
              SummaryLine("CGST", GstCalculator.formatCurrency(calculation.cgstPaise, curSym))
              SummaryLine("SGST", GstCalculator.formatCurrency(calculation.sgstPaise, curSym))
            }
            if (calculation.igstPaise > 0L) {
              SummaryLine("IGST", GstCalculator.formatCurrency(calculation.igstPaise, curSym))
            }
            if (calculation.cessPaise > 0L) {
              SummaryLine("Cess", GstCalculator.formatCurrency(calculation.cessPaise, curSym))
            }
            if (calculation.tdsPaise > 0L) {
              SummaryLine("TDS Deducted", "-${GstCalculator.formatCurrency(calculation.tdsPaise, curSym)}")
            }
            if (calculation.tcsPaise > 0L) {
              SummaryLine("TCS Collected", GstCalculator.formatCurrency(calculation.tcsPaise, curSym))
            }
            if (redeemedLoyaltyPts > 0L) {
              SummaryLine(
                "Loyalty Discount (-$redeemedLoyaltyPts pts)",
                "-${GstCalculator.formatInr(redeemedLoyaltyPts * 100L)}",
              )
            }
            if (calculation.roundOffPaise != 0L) {
              SummaryLine(
                "Round Off",
                GstCalculator.formatCurrency(calculation.roundOffPaise, curSym, includeSign = true),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                if (currencyCode == "INR") "Grand Total" else "Grand Total ($currencyCode)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Text(
                GstCalculator.formatCurrency(calculation.grandTotalPaise, curSym),
                style = TabularMoneyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                softWrap = false,
              )
            }
            if (currencyCode != "INR") {
              SummaryLine("INR Ledger Equivalent (1 $currencyCode = ₹${String.format("%.2f", fxRate)})", GstCalculator.formatInr(inrTotalPaise))
            }
          }
        }

        // Document-specific Terms & Conditions (immutable snapshot, strictly separated Invoice vs Quotation)
        com.example.ui.components.DocumentTermsSelectorSection(
          docType = BusinessConfigCodec.termsDocTypeForVoucher(voucherType.code),
          templates = invExtConfig.termsTemplates,
          selectedTemplateId = invTermsTemplateId,
          termsText = invTermsText,
          onSelectTemplate = { tpl ->
            invTermsTemplateId = tpl.id
            invTermsText = tpl.content
          },
          onTermsTextChange = { text ->
            invTermsText = text
            if (invTermsTemplateId.isNotBlank()) invTermsTemplateId = ""
          },
          onSaveAsNewTemplate = onSaveTermsTemplate?.let { cb ->
            { title, content ->
              val docT = BusinessConfigCodec.termsDocTypeForVoucher(voucherType.code)
              val newTpl = com.example.domain.TermsTemplateItem(
                id = java.util.UUID.randomUUID().toString().replace("-", "").take(12),
                docType = docT,
                title = title,
                content = content,
                isDefault = false,
                updatedAtMs = System.currentTimeMillis(),
              )
              cb(newTpl)
              invTermsTemplateId = newTpl.id
            }
          },
        )

        // Optional Invoice Header, Footer, Signature & Theme Preview (Phase 3 & 5)
        val allowCustomBanners = com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.CUSTOM_BANNERS, entitlement)
        val allowSignatureEmbed = com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)
        InvoiceBrandingCustomizationSection(
          headerEnabled = customHeaderEnabled,
          onHeaderEnabledChange = { next ->
            if (next && !allowCustomBanners) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              customHeaderEnabled = next
            }
          },
          headerText = customHeaderText,
          onHeaderTextChange = { next ->
            if (next.isNotBlank() && !allowCustomBanners) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              customHeaderText = next
            }
          },
          headerImagePath = customHeaderImagePath,
          onHeaderImageChange = { path ->
            if (path.isNotBlank() && !allowCustomBanners) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              customHeaderImagePath = path
            }
          },
          footerEnabled = customFooterEnabled,
          onFooterEnabledChange = { next ->
            if (next && !allowCustomBanners) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              customFooterEnabled = next
            }
          },
          footerText = customFooterText,
          onFooterTextChange = { next ->
            if (next.isNotBlank() && !allowCustomBanners) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              customFooterText = next
            }
          },
          footerImagePath = customFooterImagePath,
          onFooterImageChange = { path ->
            if (path.isNotBlank() && !allowCustomBanners) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              customFooterImagePath = path
            }
          },
          signaturePath = invSignaturePath,
          onSignaturePathChange = { path ->
            if (path.isNotBlank() && !allowSignatureEmbed) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.SIGNATURE_EMBED)
              return@InvoiceBrandingCustomizationSection
            }
            invSignaturePath = path
            if (path.isNotBlank()) {
              invSignatureRemoved = false
              invSignatureMode = "IMAGE"
            } else if (invSignatureMode == "IMAGE" || invTypedSigText.isBlank()) {
              invSignatureRemoved = true
            }
          },
          signatureMode = if (invSignatureRemoved) "" else invSignatureMode,
          typedSignatureText = if (invSignatureRemoved) "" else invTypedSigText,
          typedSignatureStyle = invTypedSigStyle,
          typedSignatureColorHex = invTypedSigColorHex,
          onSaveTypedSignature = { text, styleId, colorHex ->
            if (!allowSignatureEmbed) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.SIGNATURE_EMBED)
              return@InvoiceBrandingCustomizationSection
            }
            invTypedSigText = text
            invTypedSigStyle = styleId
            invTypedSigColorHex = colorHex
            invSignatureMode = "TYPED"
            invSignatureRemoved = false
          },
          onClearTypedSignature = {
            invTypedSigText = ""
            if (invSignatureMode == "TYPED") {
              invSignatureMode = if (invSignaturePath.isNotBlank()) "IMAGE" else ""
              invSignatureRemoved = invSignaturePath.isBlank()
            }
          },
          onOpenSignaturePad = {
            if (!allowSignatureEmbed) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.SIGNATURE_EMBED)
            } else {
              showInvSignaturePad = true
            }
          },
          onShowMessage = onShowMessage,
          collapsible = true,
          initiallyExpanded = customHeaderEnabled || customFooterEnabled || invSignatureRemoved,
        )

        OutlinedButton(
          onClick = { showThemePreviewSheet = true },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("create_invoice_theme_preview_btn"),
        ) {
          Icon(Icons.Filled.Palette, contentDescription = null)
          Spacer(modifier = Modifier.padding(horizontal = 4.dp))
          Text(
            "Preview & Theme (${InvoiceTheme.fromId(invThemeId).displayName})",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(modifier = Modifier.height(24.dp))
      }
    }
  }

  if (showInvDatePicker) {
    val state = rememberDatePickerState(initialSelectedDateMillis = invoiceDateMs)
    DatePickerDialog(
      onDismissRequest = { showInvDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          state.selectedDateMillis?.let { invoiceDateMs = it }
          showInvDatePicker = false
        }) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showInvDatePicker = false }) { Text(strings.cancelLabel) } },
    ) {
      DatePicker(state = state)
    }
  }

  if (showDueDatePicker) {
    val state = rememberDatePickerState(initialSelectedDateMillis = dueDateMs ?: invoiceDateMs)
    DatePickerDialog(
      onDismissRequest = { showDueDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          dueDateMs = state.selectedDateMillis
          showDueDatePicker = false
        }) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showDueDatePicker = false }) { Text(strings.cancelLabel) } },
    ) {
      DatePicker(state = state)
    }
  }

  if (showChequeDatePicker) {
    val state = rememberDatePickerState(initialSelectedDateMillis = chequeDateMs ?: System.currentTimeMillis())
    DatePickerDialog(
      onDismissRequest = { showChequeDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          chequeDateMs = state.selectedDateMillis
          showChequeDatePicker = false
        }) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { showChequeDatePicker = false }) { Text(strings.cancelLabel) } },
    ) {
      DatePicker(state = state)
    }
  }

  if (showDiscardConfirm) {
    AlertDialog(
      onDismissRequest = { showDiscardConfirm = false },
      title = { Text("Discard unsaved bill?") },
      text = { Text("You have unsaved line items or details. Going back will discard them.") },
      confirmButton = {
        Button(onClick = {
          showDiscardConfirm = false
          onBack()
        }) { Text("Discard") }
      },
      dismissButton = {
        TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep Editing") }
      },
    )
  }

  if (showPartyPicker) {
    var partySearch by remember { mutableStateOf("") }
    val matchingParties =
      remember(parties, partySearch) {
        val q = partySearch.trim()
        if (q.isEmpty()) parties
        else parties.filter { it.name.contains(q, true) || it.phone.contains(q) || it.gstin.contains(q, true) }
      }
    ModalBottomSheet(onDismissRequest = { showPartyPicker = false }) {
      Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp)) {
        Text("Select Party", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = partySearch,
          onValueChange = { partySearch = it },
          placeholder = { Text(strings.searchPartiesHint) },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (matchingParties.isEmpty()) {
          Text("No parties found. Tap New to create one.")
        } else {
          LazyColumn(
            modifier = Modifier.height(320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(matchingParties, key = { it.id }) { party ->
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
      strings = strings,
    )
  }

  if (showAddLineSheet) {
    val editTarget = editingLineIndex?.let { idx -> lines.getOrNull(idx) }
    AddInvoiceLineBottomSheet(
      catalogueItems = items,
      selectedPartyId = selectedParty?.id.orEmpty(),
      isPurchaseVoucher = voucherType == VoucherType.PURCHASE || voucherType == VoucherType.PURCHASE_ORDER || voucherType == VoucherType.DEBIT_NOTE,
      partyItemPrices = partyItemPrices,
      itemSerials = itemSerials,
      itemVariants = itemVariants,
      itemBatches = itemBatches,
      godownId = selectedGodownId,
      customColumnHeaders = invExtConfig.customColumnHeaders,
      strings = strings,
      editingLine = editTarget,
      onDismiss = {
        showAddLineSheet = false
        editingLineIndex = null
      },
      onAddLine = { line ->
        val idx = editingLineIndex
        if (idx != null && idx in lines.indices) {
          lines[idx] = line
        } else {
          lines.add(line)
        }
        showAddLineSheet = false
        editingLineIndex = null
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
          val isPur = voucherType == VoucherType.PURCHASE || voucherType == VoucherType.PURCHASE_ORDER || voucherType == VoucherType.DEBIT_NOTE
          val customRate =
            partyItemPrices.firstOrNull { it.partyId == selectedParty?.id && it.itemId == matched.id }?.customPricePaise
          val baseRate =
            when {
              isPur -> matched.purchasePricePaise
              customRate != null -> customRate
              matched.wholesalePricePaise > 0L && matched.wholesaleMinQtyMilli in 1L..1000L -> matched.wholesalePricePaise
              else -> matched.salePricePaise
            }
          if (matched.serialTracking) {
            pendingScannedSerialItem = matched to baseRate
          } else {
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
          }
        } else {
          onShowMessage("No catalogue item matches barcode: $code")
        }
      },
    )
  }

  pendingScannedSerialItem?.let { (matched, baseRate) ->
    val availableSerials = remember(itemSerials, matched.id) {
      itemSerials.filter { it.itemId == matched.id && it.status == "IN_STOCK" }
    }
    var pickedSerials by remember(matched.id) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { pendingScannedSerialItem = null },
      title = { Text("Select Serial / IMEI • ${matched.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (availableSerials.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              availableSerials.forEach { sn ->
                val list = pickedSerials.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val sel = sn.serialNo in list
                FilterChip(
                  selected = sel,
                  onClick = {
                    pickedSerials = (if (sel) list - sn.serialNo else list + sn.serialNo).joinToString(", ")
                  },
                  label = { Text(sn.serialNo) },
                )
              }
            }
          }
          OutlinedTextField(
            value = pickedSerials,
            onValueChange = { pickedSerials = it },
            label = { Text("Serial / IMEI Numbers") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(onClick = {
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
              serialNumbersJson = pickedSerials.trim(),
              godownId = selectedGodownId,
            )
          )
          pendingScannedSerialItem = null
          onShowMessage("Added ${matched.name}")
        }) { Text("Add") }
      },
      dismissButton = {
        TextButton(onClick = { pendingScannedSerialItem = null }) { Text(strings.cancelLabel) }
      },
    )
  }

  if (showAddChargeDialog) {
    var chargeName by remember { mutableStateOf("Packaging") }
    var chargeRupees by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddChargeDialog = false },
      title = { Text("Add Named Charge") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf("Packaging", "Freight", "Installation", "Loading", "Handling").forEach { preset ->
              FilterChip(
                selected = chargeName == preset,
                onClick = { chargeName = preset },
                label = { Text(preset) },
              )
            }
          }
          OutlinedTextField(
            value = chargeName,
            onValueChange = { chargeName = it },
            label = { Text("Charge Name *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = chargeRupees,
            onValueChange = { chargeRupees = it },
            label = { Text("Amount (₹) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(onClick = {
          val paise = GstCalculator.parseRupeesToPaise(chargeRupees)
          if (chargeName.isNotBlank() && paise > 0L) {
            namedCharges.add(NamedChargeItem(chargeName.trim(), paise))
            extraChargesRupees = GstCalculator.paiseToPlainRupees(namedCharges.sumOf { it.amountPaise })
            showAddChargeDialog = false
          }
        }) { Text("Add Charge") }
      },
      dismissButton = {
        TextButton(onClick = { showAddChargeDialog = false }) { Text(strings.cancelLabel) }
      },
    )
  }

  if (showInvSignaturePad) {
    val sigFile = remember(business.id) { File(context.filesDir, "branding/sig_inv_${System.currentTimeMillis() % 100000}.png") }
    SignaturePadSheet(
      outputFile = sigFile,
      onDismiss = { showInvSignaturePad = false },
      onSaved = { path ->
        invSignaturePath = path
        invSignatureMode = "IMAGE"
        invSignatureRemoved = false
        showInvSignaturePad = false
      },
    )
  }

  if (showThemePreviewSheet) {
    val partyObj = selectedParty
    val draftInvEntity = InvoiceEntity(
      id = editingInvoice?.invoice?.id ?: "draft_preview",
      userId = business.userId,
      businessId = business.id,
      partyId = partyObj?.id ?: "",
      partyName = partyObj?.name ?: "Sample Customer",
      partyGstin = partyObj?.gstin ?: "",
      partyStateCode = partyObj?.stateCode ?: business.stateCode,
      voucherType = voucherType.code,
      invoiceNumber = editingInvoice?.invoice?.invoiceNumber ?: "${business.invoicePrefix}${business.nextInvoiceNumber}",
      invoiceSeq = business.nextInvoiceNumber,
      invoiceDateMs = invoiceDateMs,
      dueDateMs = dueDateMs,
      supplyType = calculation.supplyType.name,
      gstInvoice = effectiveGstFlag,
      subtotalPaise = calculation.subtotalPaise,
      discountPaise = calculation.totalDiscountPaise,
      additionalChargesPaise = calculation.additionalChargesPaise,
      cgstPaise = calculation.cgstPaise,
      sgstPaise = calculation.sgstPaise,
      igstPaise = calculation.igstPaise,
      cessPaise = calculation.cessPaise,
      tdsPaise = calculation.tdsPaise,
      tcsPaise = calculation.tcsPaise,
      roundOffPaise = calculation.roundOffPaise,
      grandTotalPaise = calculation.grandTotalPaise,
      paidPaise = if (voucherType.partyBalanceSign == 0) 0L else GstCalculator.parseRupeesToPaise(paidRupees),
      status = "UNPAID",
      notes = notes,
      extraChargesJson = BusinessConfigCodec.encodeExtraCharges(namedCharges),
    )
    val draftLines = calculation.lines.mapIndexed { idx, cl ->
      InvoiceLineEntity(
        id = "dl_$idx",
        invoiceId = draftInvEntity.id,
        itemId = cl.itemId,
        name = cl.name,
        hsnSac = cl.hsnSac,
        unit = cl.unit,
        qtyMilli = cl.qtyMilli,
        ratePaise = cl.ratePaise,
        discountPaise = cl.discountPaise,
        taxRateBps = cl.taxRateBps,
        taxablePaise = cl.taxablePaise,
        cgstPaise = cl.cgstPaise,
        sgstPaise = cl.sgstPaise,
        igstPaise = cl.igstPaise,
        cessPaise = cl.cessPaise,
        totalPaise = cl.totalPaise,
        freeQtyMilli = cl.freeQtyMilli,
        batchNo = cl.batchNo,
      )
    }
    InvoiceThemePickerSheet(
      currentThemeId = invThemeId,
      currentColorHex = invColorHex,
      business = business,
      invoiceWithLines = if (draftLines.isNotEmpty()) InvoiceWithLines(draftInvEntity, draftLines) else null,
      party = partyObj,
      renderOptions = InvoiceRenderOptions(
        showSignature = !invSignatureRemoved,
        headerEnabledOverride = customHeaderEnabled,
        headerTextOverride = customHeaderText,
        headerImagePathOverride = customHeaderImagePath,
        footerEnabledOverride = customFooterEnabled,
        footerTextOverride = customFooterText,
        footerImagePathOverride = customFooterImagePath,
        signaturePathOverride = invSignaturePath,
        signatureModeOverride = if (!invSignatureRemoved) invSignatureMode.ifBlank { null } else null,
        typedSignatureTextOverride = if (!invSignatureRemoved) invTypedSigText else "",
        typedSignatureStyleOverride = invTypedSigStyle,
        typedSignatureColorHexOverride = invTypedSigColorHex,
        termsOverride = invTermsText,
        showKarobarFooter = com.example.domain.FeatureGate.showKarobarFooter(entitlement),
      ),
      entitlement = entitlement,
      onRequestUpgrade = { feat ->
        showThemePreviewSheet = false
        onRequestUpgrade?.invoke(feat)
      },
      onDismiss = { showThemePreviewSheet = false },
      onSelect = { tid, colorHex ->
        invThemeId = tid
        invColorHex = colorHex
        showThemePreviewSheet = false
      },
    )
  }
}

@Composable
private fun SummaryLine(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onPrimaryContainer,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = value,
      style = TabularMoneyMedium,
      color = MaterialTheme.colorScheme.onPrimaryContainer,
      maxLines = 1,
      softWrap = false,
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
  itemSerials: List<ItemSerialEntity> = emptyList(),
  itemVariants: List<ItemVariantEntity> = emptyList(),
  itemBatches: List<ItemBatchEntity> = emptyList(),
  godownId: String = "",
  customColumnHeaders: List<String> = emptyList(),
  strings: AppStrings = AppLocalization.forLang("en"),
  editingLine: InvoiceLineInput? = null,
  onDismiss: () -> Unit,
  onAddLine: (InvoiceLineInput) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val focusManager = LocalFocusManager.current
  val nextFocusActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
  val doneFocusActions = KeyboardActions(onDone = { focusManager.clearFocus() })
  var catSearch by remember { mutableStateOf("") }
  var selectedItemId by remember(editingLine) { mutableStateOf(editingLine?.itemId ?: "") }
  var selectedVariantId by remember(editingLine) { mutableStateOf(editingLine?.variantId ?: "") }
  var selectedCatItem by remember(editingLine, catalogueItems) {
    mutableStateOf(editingLine?.let { e -> catalogueItems.firstOrNull { it.id == e.itemId } })
  }
  var name by remember(editingLine) { mutableStateOf(editingLine?.name ?: "") }
  var hsn by remember(editingLine) { mutableStateOf(editingLine?.hsnSac ?: "") }
  var unit by remember(editingLine) { mutableStateOf(editingLine?.unit ?: "PCS") }
  var useAltUnit by remember { mutableStateOf(false) }
  var qtyText by remember(editingLine) {
    mutableStateOf(editingLine?.let { GstCalculator.formatQty(it.qtyMilli) } ?: "1")
  }
  var freeQtyText by remember(editingLine) {
    mutableStateOf(editingLine?.freeQtyMilli?.takeIf { it > 0L }?.let { GstCalculator.formatQty(it) } ?: "")
  }
  var rateText by remember(editingLine) {
    mutableStateOf(editingLine?.let { GstCalculator.paiseToPlainRupees(it.ratePaise) } ?: "")
  }
  var rateManuallyEdited by remember(editingLine) { mutableStateOf(editingLine != null) }
  var discountText by remember(editingLine) {
    mutableStateOf(editingLine?.discountPaise?.takeIf { it > 0L }?.let { GstCalculator.paiseToPlainRupees(it) } ?: "")
  }
  var batchNo by remember(editingLine) { mutableStateOf(editingLine?.batchNo ?: "") }
  var cessText by remember(editingLine) {
    mutableStateOf(editingLine?.cessRateBps?.takeIf { it > 0 }?.let { "${it / 100.0}" } ?: "")
  }
  var taxBps by remember(editingLine) { mutableIntStateOf(editingLine?.taxRateBps ?: 1800) }
  var taxInclusive by remember(editingLine) { mutableStateOf(editingLine?.taxInclusive ?: false) }
  var serialNumbersText by remember(editingLine) { mutableStateOf(editingLine?.serialNumbersJson ?: "") }
  val customColumnValues = remember(editingLine) {
    mutableStateMapOf<String, String>().apply {
      putAll(BusinessConfigCodec.parseLineColumnValues(editingLine?.customColumnsJson.orEmpty()))
    }
  }

  fun resolveAutoRatePaise(cat: ItemEntity?, enteredQtyMilli: Long, altMode: Boolean): Pair<Long, Boolean> {
    if (cat == null) return 0L to false
    val baseQty =
      if (altMode && cat.altUnit.isNotBlank() && cat.altUnitConversionMilli > 0L) {
        (enteredQtyMilli * cat.altUnitConversionMilli) / 1000L
      } else enteredQtyMilli
    val customRate = partyItemPrices.firstOrNull { it.partyId == selectedPartyId && it.itemId == cat.id }?.customPricePaise
    var isWholesale = false
    val baseRate =
      when {
        isPurchaseVoucher && cat.purchasePricePaise > 0L -> cat.purchasePricePaise
        customRate != null -> customRate
        !isPurchaseVoucher && cat.wholesalePricePaise > 0L && cat.wholesaleMinQtyMilli > 0L && baseQty >= cat.wholesaleMinQtyMilli -> {
          isWholesale = true
          cat.wholesalePricePaise
        }
        else -> cat.salePricePaise
      }
    val displayRate =
      if (altMode && cat.altUnit.isNotBlank() && cat.altUnitConversionMilli > 0L) {
        ((baseRate.toDouble() * cat.altUnitConversionMilli.toDouble()) / 1000.0).roundToLong()
      } else baseRate
    return displayRate to isWholesale
  }

  val enteredQtyMilli = GstCalculator.parseQtyToMilli(qtyText).coerceAtLeast(0L)
  val wholesaleTierActive =
    selectedCatItem?.let { cat ->
      val customRate = partyItemPrices.firstOrNull { it.partyId == selectedPartyId && it.itemId == cat.id }?.customPricePaise
      val effQty =
        if (useAltUnit && cat.altUnit.isNotBlank() && cat.altUnitConversionMilli > 0L) {
          (enteredQtyMilli * cat.altUnitConversionMilli) / 1000L
        } else enteredQtyMilli
      !isPurchaseVoucher && customRate == null && cat.wholesalePricePaise > 0L && cat.wholesaleMinQtyMilli > 0L && effQty >= cat.wholesaleMinQtyMilli
    } ?: false

  val filteredCatalogue =
    remember(catalogueItems, catSearch) {
      val q = catSearch.trim()
      if (q.isEmpty()) catalogueItems
      else catalogueItems.filter { it.name.contains(q, true) || it.sku.contains(q, true) || it.hsnSac.contains(q, true) }
    }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(if (editingLine == null) "Add Line Item" else "Edit Line Item", style = MaterialTheme.typography.headlineSmall)

      if (catalogueItems.isNotEmpty()) {
        OutlinedTextField(
          value = catSearch,
          onValueChange = { catSearch = it },
          placeholder = { Text(strings.searchItemsHint) },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("line_catalogue_search"),
        )
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(filteredCatalogue, key = { it.id }) { cat ->
            val isSel = selectedItemId == cat.id
            Card(
              colors = CardDefaults.cardColors(
                containerColor = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
              ),
              modifier = Modifier.fillMaxWidth().clickable {
                selectedItemId = cat.id
                selectedVariantId = ""
                selectedCatItem = cat
                useAltUnit = false
                rateManuallyEdited = false
                name = cat.name
                hsn = cat.hsnSac
                unit = cat.unit
                val curQty = GstCalculator.parseQtyToMilli(qtyText).coerceAtLeast(1000L)
                val (pickedPaise, _) = resolveAutoRatePaise(cat, curQty, false)
                rateText = GstCalculator.paiseToPlainRupees(pickedPaise)
                taxBps = cat.taxRateBps
                taxInclusive = cat.taxInclusive
                batchNo = cat.batchNo
                cessText = if (cat.cessRateBps > 0) "${cat.cessRateBps / 100.0}" else ""
                serialNumbersText = ""
              },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(cat.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(
                    "Stock: ${GstCalculator.formatQty(cat.stockQtyMilli)} ${cat.unit} • GST ${GstCalculator.formatTaxRate(cat.taxRateBps)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  GstCalculator.formatInr(if (isPurchaseVoucher) cat.purchasePricePaise else cat.salePricePaise),
                  style = TabularMoneyMedium,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }

      val variantsForSelected =
        remember(itemVariants, selectedItemId) {
          if (selectedItemId.isBlank()) emptyList() else itemVariants.filter { it.itemId == selectedItemId }
        }
      if (variantsForSelected.isNotEmpty()) {
        Text(
          "Item Variants (${variantsForSelected.size})",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          variantsForSelected.forEach { v ->
            val vRate =
              if (isPurchaseVoucher && v.purchasePricePaise > 0L) v.purchasePricePaise
              else if (!isPurchaseVoucher && v.salePricePaise > 0L) v.salePricePaise
              else (selectedCatItem?.salePricePaise ?: 0L)
            FilterChip(
              selected = selectedVariantId == v.id,
              onClick = {
                selectedVariantId = v.id
                selectedCatItem?.let { cat ->
                  name = "${cat.name} (${v.variantName})"
                  rateText = GstCalculator.paiseToPlainRupees(vRate)
                  rateManuallyEdited = true
                }
              },
              label = { Text("${v.variantName} • ${GstCalculator.formatInr(vRate)} (${GstCalculator.formatQty(v.stockQtyMilli)})") },
            )
          }
        }
      }

      var nameTouched by remember(editingLine) { mutableStateOf(false) }
      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          nameTouched = true
        },
        label = { Text("Item / Description *") },
        isError = nameTouched && name.isBlank(),
        supportingText = if (nameTouched && name.isBlank()) {
          { Text("Enter an item name or pick one from the catalogue above") }
        } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = nextFocusActions,
        modifier = Modifier.fillMaxWidth().testTag("line_item_name_input"),
      )

      val catWithAlt = selectedCatItem?.takeIf { it.altUnit.isNotBlank() && it.altUnitConversionMilli > 0L }
      if (catWithAlt != null) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = !useAltUnit,
            onClick = {
              useAltUnit = false
              unit = catWithAlt.unit
              if (!rateManuallyEdited) {
                val (r, _) = resolveAutoRatePaise(catWithAlt, GstCalculator.parseQtyToMilli(qtyText).coerceAtLeast(1000L), false)
                rateText = GstCalculator.paiseToPlainRupees(r)
              }
            },
            label = { Text(catWithAlt.unit) },
            modifier = Modifier.testTag("unit_chip_${catWithAlt.unit}"),
          )
          FilterChip(
            selected = useAltUnit,
            onClick = {
              useAltUnit = true
              unit = catWithAlt.altUnit
              if (!rateManuallyEdited) {
                val (r, _) = resolveAutoRatePaise(catWithAlt, GstCalculator.parseQtyToMilli(qtyText).coerceAtLeast(1000L), true)
                rateText = GstCalculator.paiseToPlainRupees(r)
              }
            },
            label = { Text("${catWithAlt.altUnit} (1 = ${GstCalculator.formatQty(catWithAlt.altUnitConversionMilli)} ${catWithAlt.unit})") },
            modifier = Modifier.testTag("unit_chip_${catWithAlt.altUnit}"),
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = qtyText,
          onValueChange = { raw ->
            qtyText = raw
            val cat = selectedCatItem
            if (cat != null && !rateManuallyEdited) {
              val qm = GstCalculator.parseQtyToMilli(raw).coerceAtLeast(1L)
              val (r, _) = resolveAutoRatePaise(cat, qm, useAltUnit)
              rateText = GstCalculator.paiseToPlainRupees(r)
            }
          },
          label = { Text("Qty ($unit)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("line_item_qty_input"),
        )
        OutlinedTextField(
          value = rateText,
          onValueChange = {
            rateText = it
            rateManuallyEdited = true
          },
          label = { Text("Rate / $unit *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("line_item_rate_input"),
        )
      }

      if (wholesaleTierActive) {
        StatusPill(
          text = strings.wholesaleApplied,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.testTag("wholesale_applied_badge"),
        )
      }

      if (useAltUnit && catWithAlt != null && enteredQtyMilli > 0L) {
        val convQtyMilli = (enteredQtyMilli * catWithAlt.altUnitConversionMilli) / 1000L
        val convRate =
          ((GstCalculator.parseRupeesToPaise(rateText).toDouble() * 1000.0) / catWithAlt.altUnitConversionMilli.toDouble()).roundToLong()
        Text(
          "Stock conversion: ${GstCalculator.formatQty(convQtyMilli)} ${catWithAlt.unit} @ ${GstCalculator.formatInr(convRate)}/${catWithAlt.unit}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (selectedCatItem?.serialTracking == true || serialNumbersText.isNotBlank()) {
        val availableSerials =
          remember(itemSerials, selectedItemId) {
            itemSerials.filter { it.itemId == selectedItemId && it.status == "IN_STOCK" }
          }
        Text(strings.serialNumbers, style = MaterialTheme.typography.labelMedium)
        if (!isPurchaseVoucher && availableSerials.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            availableSerials.forEach { sn ->
              val currentList = serialNumbersText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
              val selected = sn.serialNo in currentList
              FilterChip(
                selected = selected,
                onClick = {
                  val nextList = if (selected) currentList - sn.serialNo else currentList + sn.serialNo
                  serialNumbersText = nextList.joinToString(", ")
                },
                label = { Text(sn.serialNo) },
                modifier = Modifier.testTag("serial_pick_${sn.serialNo}"),
              )
            }
          }
        }
        OutlinedTextField(
          value = serialNumbersText,
          onValueChange = { serialNumbersText = it },
          label = { Text(if (isPurchaseVoucher) "Add Serial / IMEI (comma separated)" else "Serial / IMEI Numbers") },
          singleLine = false,
          maxLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("line_serials_input"),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = discountText,
          onValueChange = { discountText = it },
          label = { Text("Discount") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = hsn,
          onValueChange = { hsn = it.take(12) },
          label = { Text("HSN / SAC") },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = freeQtyText,
          onValueChange = { freeQtyText = it },
          label = { Text("Free Qty") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = cessText,
          onValueChange = { cessText = it },
          label = { Text("Cess %") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
          keyboardActions = nextFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = batchNo,
          onValueChange = { batchNo = it },
          label = { Text("Batch #") },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = doneFocusActions,
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }

      val matchingBatches =
        remember(itemBatches, selectedItemId) {
          if (selectedItemId.isBlank()) emptyList()
          else itemBatches.filter { it.itemId == selectedItemId && !it.deleted }
        }
      if (matchingBatches.isNotEmpty()) {
        Text(strings.multiBatchLabel, style = MaterialTheme.typography.labelMedium)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          matchingBatches.forEachIndexed { idx, b ->
            FilterChip(
              selected = batchNo == b.batchNo,
              onClick = {
                batchNo = b.batchNo
                if (b.salePricePaise > 0L && !isPurchaseVoucher) {
                  rateText = GstCalculator.paiseToPlainRupees(b.salePricePaise)
                  rateManuallyEdited = true
                }
              },
              label = { Text("${if (idx == 0) "FEFO • " else ""}${b.batchNo} (${GstCalculator.formatQty(b.qtyMilli)})") },
              modifier = Modifier.testTag("pick_batch_${b.batchNo}"),
            )
          }
        }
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

      FullRowToggleItem(
        label = "Rate includes GST",
        checked = taxInclusive,
        onCheckedChange = { taxInclusive = it },
      )

      if (customColumnHeaders.isNotEmpty()) {
        Text("Custom Invoice Columns", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        customColumnHeaders.forEach { colHeader ->
          OutlinedTextField(
            value = customColumnValues[colHeader].orEmpty(),
            onValueChange = { customColumnValues[colHeader] = it },
            label = { Text(colHeader) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      val previewQtyMilli = GstCalculator.parseQtyToMilli(qtyText).coerceAtLeast(0L)
      val previewRatePaise = GstCalculator.parseRupeesToPaise(rateText)
      val previewDiscPaise = GstCalculator.parseRupeesToPaise(discountText)
      val previewCessBps = ((cessText.toDoubleOrNull() ?: 0.0) * 100).toInt().coerceIn(0, 10000)
      val previewComputed = remember(previewQtyMilli, previewRatePaise, previewDiscPaise, taxBps, taxInclusive, previewCessBps, name) {
        if (name.isBlank() || previewQtyMilli <= 0L) null
        else GstCalculator.calculateInvoice(
          lines = listOf(
            InvoiceLineInput(
              itemId = selectedItemId,
              name = name.trim(),
              hsnSac = hsn.trim(),
              unit = unit.ifBlank { "PCS" },
              qtyMilli = previewQtyMilli,
              ratePaise = previewRatePaise,
              discountPaise = previewDiscPaise,
              taxRateBps = taxBps,
              taxInclusive = taxInclusive,
              cessRateBps = previewCessBps,
            )
          ),
          businessStateCode = "27",
          partyStateCode = "27",
          gstInvoice = true,
        ).lines.firstOrNull()
      }
      if (previewComputed != null) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          shape = KarobarShapes.Card,
          modifier = Modifier.fillMaxWidth().testTag("line_preview_total_bar"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Line Total (incl. GST ${GstCalculator.formatTaxRate(taxBps)})",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              GstCalculator.formatInr(previewComputed.totalPaise),
              style = TabularMoneyMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      Button(
        onClick = {
          val rawQtyMilli = GstCalculator.parseQtyToMilli(qtyText).coerceAtLeast(1L)
          val rawRatePaise = GstCalculator.parseRupeesToPaise(rateText)
          val (finalQtyMilli, finalRatePaise, finalUnit) =
            if (useAltUnit && catWithAlt != null) {
              val baseQ = ((rawQtyMilli * catWithAlt.altUnitConversionMilli) / 1000L).coerceAtLeast(1L)
              val baseR = ((rawRatePaise.toDouble() * 1000.0) / catWithAlt.altUnitConversionMilli.toDouble()).roundToLong()
              Triple(baseQ, baseR, catWithAlt.unit)
            } else {
              Triple(rawQtyMilli, rawRatePaise, unit.ifBlank { "PCS" })
            }
          val freeQtyMilli = GstCalculator.parseQtyToMilli(freeQtyText).coerceAtLeast(0L)
          val discPaise = GstCalculator.parseRupeesToPaise(discountText)
          val cessBps = ((cessText.toDoubleOrNull() ?: 0.0) * 100).toInt().coerceIn(0, 10000)
          if (name.trim().isNotEmpty()) {
            onAddLine(
              InvoiceLineInput(
                itemId = selectedItemId,
                name = name.trim(),
                hsnSac = hsn.trim(),
                unit = finalUnit,
                qtyMilli = finalQtyMilli,
                ratePaise = finalRatePaise,
                discountPaise = discPaise,
                taxRateBps = taxBps,
                taxInclusive = taxInclusive,
                cessRateBps = cessBps,
                freeQtyMilli = freeQtyMilli,
                batchNo = batchNo.trim(),
                serialNumbersJson = serialNumbersText.trim(),
                godownId = godownId,
                variantId = selectedVariantId,
                customColumnsJson = BusinessConfigCodec.encodeLineColumnValues(customColumnValues),
              )
            )
          }
        },
        enabled = name.isNotBlank(),
        shape = KarobarShapes.Card,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("confirm_add_line_btn"),
      ) {
        Text(if (editingLine == null) "Add to Bill" else "Update Line")
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}
