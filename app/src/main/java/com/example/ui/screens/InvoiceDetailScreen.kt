package com.example.ui.screens

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceLineInput
import com.example.domain.InvoiceTheme
import com.example.domain.ReportsAndComplianceEngine
import com.example.domain.SupplyType
import com.example.domain.VoucherType
import com.example.pdf.EscPosThermalPrinter
import com.example.pdf.InvoicePdfGenerator
import com.example.pdf.InvoiceRenderOptions
import com.example.pdf.QrAndBarcodeHelper
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.FullRowToggleItem
import com.example.ui.components.InvoicePdfViewerDialog
import com.example.ui.components.InvoiceStatusPill
import com.example.ui.components.KarobarBottomSheetDialog
import com.example.ui.components.PayMorphButton
import com.example.ui.components.PayMorphState
import com.example.ui.components.StatusPill
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import com.example.ui.theme.KarobarShapes
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailScreen(
  business: BusinessEntity,
  party: PartyEntity?,
  invoiceWithLines: InvoiceWithLines,
  onBack: () -> Unit,
  onRecordPayment: (
    party: PartyEntity,
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
  ) -> Unit,
  onCancelInvoice: (String) -> Unit,
  onShowMessage: (String) -> Unit,
  onConvertVoucher: (sourceId: String, targetType: String) -> Unit = { _, _ -> },
  onMoveToRecycleBin: (String) -> Unit = {},
  printerPaperWidthMm: Int = 80,
  savedPrinterMac: String = "",
  strings: AppStrings = AppLocalization.forLang("en"),
  payments: List<PaymentEntity> = emptyList(),
  bankAccounts: List<BankAccountEntity> = emptyList(),
  invoiceRenderOptions: InvoiceRenderOptions = InvoiceRenderOptions(),
  onEditInvoice: (String) -> Unit = {},
  onDuplicateInvoice: (String) -> Unit = {},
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
  initialOpenThermal: Boolean = false,
  onDeletePayment: ((PaymentEntity) -> Unit)? = null,
  onUpdatePayment: ((PaymentEntity, Long, String, String, String, Long) -> Unit)? = null,
  onConvertVoucherPartial: ((sourceId: String, targetType: VoucherType, selectedLines: List<InvoiceLineInput>, returnReason: String) -> Unit)? = null,
  allInvoices: List<InvoiceWithLines> = emptyList(),
  onOpenVoucher: ((String) -> Unit)? = null,
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((com.example.domain.GatedFeature) -> Unit)? = null,
  onPdfShared: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current
  val inv = invoiceWithLines.invoice
  val voucherType = VoucherType.fromCode(inv.voucherType)
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showCancelDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showPaymentSheet by remember { mutableStateOf(false) }
  var payMorphState by remember(inv.id) { mutableStateOf(PayMorphState.IDLE) }
  LaunchedEffect(payMorphState) {
    if (payMorphState == PayMorphState.DONE) {
      kotlinx.coroutines.delay(1400L)
      payMorphState = PayMorphState.IDLE
    }
  }
  var showThemePicker by remember { mutableStateOf(false) }
  val resolvedCustom = remember(business, inv, invoiceRenderOptions) {
    InvoicePdfGenerator.resolveCustomization(business, inv, invoiceRenderOptions)
  }
  var showShareConfigSheet by remember { mutableStateOf(false) }
  var renderOptHsn by remember(invoiceRenderOptions) { mutableStateOf(invoiceRenderOptions.showHsn) }
  var renderOptBank by remember(invoiceRenderOptions) { mutableStateOf(invoiceRenderOptions.showBank) }
  var renderOptSign by remember(resolvedCustom) { mutableStateOf(resolvedCustom.showSignature) }
  var renderOptFreeQty by remember(invoiceRenderOptions) { mutableStateOf(invoiceRenderOptions.showFreeQty) }
  var renderOptBal by remember(invoiceRenderOptions) { mutableStateOf(invoiceRenderOptions.includeBalanceDue) }
  var renderOptHeader by remember(resolvedCustom) { mutableStateOf(resolvedCustom.headerEnabled) }
  var renderOptFooter by remember(resolvedCustom) { mutableStateOf(resolvedCustom.footerEnabled) }
  var viewingPdfState by remember { mutableStateOf<Triple<File?, BusinessEntity, InvoiceRenderOptions>?>(null) }
  var showThermalDialog by remember { mutableStateOf(false) }
  var thermalReceiptPayment by remember { mutableStateOf<PaymentEntity?>(null) }
  var pendingThermalPayment by remember { mutableStateOf<PaymentEntity?>(null) }
  var preferredPrinterMac by remember(savedPrinterMac) { mutableStateOf(savedPrinterMac) }
  var deletingLinkedPayment by remember { mutableStateOf<PaymentEntity?>(null) }
  var editingLinkedPayment by remember { mutableStateOf<PaymentEntity?>(null) }
  var partialConvertTarget by remember { mutableStateOf<VoucherType?>(null) }
  var showBtPermissionDialog by remember { mutableStateOf(false) }
  var pairedDevices by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }

  LaunchedEffect(initialOpenThermal) {
    if (initialOpenThermal) {
      if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.THERMAL_PRINT, entitlement)) {
        onRequestUpgrade?.invoke(com.example.domain.GatedFeature.THERMAL_PRINT)
        return@LaunchedEffect
      }
      val btPermGranted =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
          ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
      if (btPermGranted) {
        pairedDevices = EscPosThermalPrinter.getPairedDevices(context)
      }
      showThermalDialog = true
    }
  }

  val btPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        pairedDevices = EscPosThermalPrinter.getPairedDevices(context)
        val pendingPay = pendingThermalPayment
        pendingThermalPayment = null
        if (pendingPay != null) {
          thermalReceiptPayment = pendingPay
        } else {
          showThermalDialog = true
        }
      } else {
        pendingThermalPayment = null
        showBtPermissionDialog = true
      }
    }

  val balanceDue = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)
  val linkedPayments = remember(payments, inv.id) { payments.filter { it.invoiceId == inv.id } }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(inv.invoiceNumber) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("invoice_detail_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (inv.status != "CANCELLED") {
            IconButton(
              onClick = { onEditInvoice(inv.id) },
              modifier = Modifier.testTag("edit_invoice_btn"),
            ) {
              Icon(Icons.Filled.Edit, contentDescription = "Edit Voucher")
            }
          }
          IconButton(
            onClick = { onDuplicateInvoice(inv.id) },
            modifier = Modifier.testTag("duplicate_invoice_btn"),
          ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate Voucher")
          }
          if (inv.status != "CANCELLED") {
            IconButton(
              onClick = { showCancelDialog = true },
              modifier = Modifier.testTag("cancel_invoice_btn"),
            ) {
              Icon(Icons.Filled.Cancel, contentDescription = "Cancel Invoice")
            }
          }
          IconButton(onClick = { showDeleteDialog = true }) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Move to Recycle Bin")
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(inv.partyName, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                  "${voucherType.shortLabel} • ${dateFmt.format(Date(inv.invoiceDateMs))} • ${
                    if (inv.supplyType == SupplyType.INTRA_STATE.name) "Intra-State" else "Inter-State"
                  }",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              InvoiceStatusPill(inv.status)
            }

            if (inv.partyGstin.isNotBlank()) {
              Text(
                "Party GSTIN: ${inv.partyGstin}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (inv.sourceVoucherId.isNotBlank()) {
              val srcInv = allInvoices.firstOrNull { it.invoice.id == inv.sourceVoucherId }?.invoice
              TextButton(
                onClick = { onOpenVoucher?.invoke(inv.sourceVoucherId) },
                enabled = onOpenVoucher != null,
              ) {
                Text("Source Voucher: #${srcInv?.invoiceNumber ?: inv.sourceVoucherId.take(8)} ->")
              }
            }
            val convertedChildren = remember(allInvoices, inv.id) {
              allInvoices.filter { it.invoice.sourceVoucherId == inv.id && !it.invoice.deleted }
            }
            convertedChildren.forEach { child ->
              TextButton(
                onClick = { onOpenVoucher?.invoke(child.invoice.id) },
                enabled = onOpenVoucher != null,
              ) {
                Text("${strings.convertedLabel} -> #${child.invoice.invoiceNumber} (${VoucherType.fromCode(child.invoice.voucherType).shortLabel})")
              }
            }
            if (inv.dueDateMs != null) {
              val isOverdue = balanceDue > 0L && inv.status != "CANCELLED" && inv.dueDateMs < System.currentTimeMillis()
              Text(
                "${strings.dueDateLabel}: ${dateFmt.format(Date(inv.dueDateMs))}${if (isOverdue) " (${strings.overdueBillsLabel})" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (inv.poNumber.isNotBlank() || inv.shippingAddress.isNotBlank() || inv.ewayBillNo.isNotBlank() || inv.vehicleNo.isNotBlank()) {
              if (inv.poNumber.isNotBlank()) {
                Text("PO #: ${inv.poNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (inv.shippingAddress.isNotBlank()) {
                Text("Ship To: ${inv.shippingAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (inv.ewayBillNo.isNotBlank() || inv.vehicleNo.isNotBlank() || inv.transporterName.isNotBlank()) {
                Text(
                  listOfNotNull(
                    inv.ewayBillNo.takeIf { it.isNotBlank() }?.let { "E-Way: $it" },
                    inv.vehicleNo.takeIf { it.isNotBlank() }?.let { "Veh: $it" },
                    inv.transporterName.takeIf { it.isNotBlank() }?.let { "Transporter: $it" },
                  ).joinToString(" • "),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            if (business.gstRegType == "COMPOSITION" && voucherType == VoucherType.SALES_INVOICE) {
              Text(
                strings.compositionSupplyNotice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Grand Total", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                Text(GstCalculator.formatInr(inv.grandTotalPaise), style = TabularMoneyLarge, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
              Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                Text("Balance Due", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                Text(
                  GstCalculator.formatInr(balanceDue),
                  style = TabularMoneyLarge,
                  color = if (balanceDue > 0L) ledgerColors.pay else ledgerColors.collect,
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Spacer(modifier = Modifier.height(4.dp))

            val actionPad = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            val hasBalanceDue = balanceDue > 0L && inv.status != "CANCELLED" && party != null

            if (hasBalanceDue || payMorphState == PayMorphState.DONE) {
              PayMorphButton(
                label = "Receive Payment",
                doneLabel = "Payment Recorded!",
                state = payMorphState,
                onClick = { showPaymentSheet = true },
                testTag = "record_invoice_payment_btn",
                modifier = Modifier.fillMaxWidth(),
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = {
                  val file = runCatching {
                    InvoicePdfGenerator.generatePdfFile(
                      context = context,
                      business = business,
                      party = party,
                      invoiceWithLines = invoiceWithLines,
                      theme = InvoiceTheme.fromId(resolvedCustom.themeId),
                      thermalWidthMm = printerPaperWidthMm,
                      options = invoiceRenderOptions,
                    )
                  }.getOrNull()
                  viewingPdfState = Triple(file, business, invoiceRenderOptions)
                },
                shape = KarobarShapes.Card,
                contentPadding = actionPad,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("view_invoice_pdf_btn"),
              ) {
                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("View PDF", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }

              if (hasBalanceDue) {
                FilledTonalButton(
                  onClick = {
                    val res =
                      InvoicePdfGenerator.generateAndShareInvoice(
                        context = context,
                        business = business,
                        party = party,
                        invoiceWithLines = invoiceWithLines,
                        thermalWidthMm = printerPaperWidthMm,
                        options = invoiceRenderOptions,
                      )
                    if (res.isFailure) {
                      onShowMessage("Unable to generate PDF: ${res.exceptionOrNull()?.message}")
                    } else {
                      onPdfShared?.invoke()
                    }
                  },
                  shape = KarobarShapes.Card,
                  contentPadding = actionPad,
                  modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("share_invoice_pdf_btn"),
                ) {
                  Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                  Text("Share PDF", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
              } else {
                Button(
                  onClick = {
                    val res =
                      InvoicePdfGenerator.generateAndShareInvoice(
                        context = context,
                        business = business,
                        party = party,
                        invoiceWithLines = invoiceWithLines,
                        thermalWidthMm = printerPaperWidthMm,
                        options = invoiceRenderOptions,
                      )
                    if (res.isFailure) {
                      onShowMessage("Unable to generate PDF: ${res.exceptionOrNull()?.message}")
                    } else {
                      onPdfShared?.invoke()
                    }
                  },
                  shape = KarobarShapes.Card,
                  contentPadding = actionPad,
                  modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("share_invoice_pdf_btn"),
                ) {
                  Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                  Text("Share PDF", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
              }
            }

            OutlinedButton(
              onClick = {
                val upiLink =
                  if (business.upiId.isNotBlank() && balanceDue > 0L)
                    "\nPay via UPI: ${QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, balanceDue, inv.invoiceNumber)}"
                  else ""
                val summary = buildString {
                  appendLine("*${business.legalName}*")
                  appendLine("${voucherType.label} #${inv.invoiceNumber} (${dateFmt.format(Date(inv.invoiceDateMs))})")
                  appendLine("Party: ${inv.partyName}")
                  invoiceWithLines.lines.take(8).forEach { l ->
                    appendLine("• ${l.name} x ${GstCalculator.formatQty(l.qtyMilli)} ${l.unit} = ${GstCalculator.formatInr(l.totalPaise)}")
                  }
                  appendLine("Total: ${GstCalculator.formatInr(inv.grandTotalPaise)}")
                  if (balanceDue > 0L) append("Balance Due: ${GstCalculator.formatInr(balanceDue)}$upiLink")
                }
                val phoneDigits = party?.phone.orEmpty().filter { it.isDigit() }.let { d -> if (d.length == 10) "91$d" else d }
                val waLaunched =
                  if (phoneDigits.length >= 10) {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phoneDigits?text=${Uri.encode(summary)}")))
                    }.isSuccess
                  } else false
                if (!waLaunched) {
                  context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, summary)
                  }, strings.whatsappBillLabel))
                }
              },
              shape = KarobarShapes.Card,
              border = BorderStroke(1.dp, ledgerColors.whatsappTeal.copy(alpha = 0.5f)),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = ledgerColors.whatsappTeal),
              contentPadding = actionPad,
              modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("invoice_whatsapp_share_btn"),
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.padding(horizontal = 4.dp))
              Text("Share on WhatsApp", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
              "Print, Customize & Export",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = { showThemePicker = true },
                shape = KarobarShapes.Card,
                contentPadding = actionPad,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
              ) {
                Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Theme PDF", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = { showShareConfigSheet = true },
                shape = KarobarShapes.Card,
                contentPadding = actionPad,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("invoice_share_config_btn"),
              ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Share Options", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(
                onClick = {
                  if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.THERMAL_PRINT, entitlement)) {
                    onRequestUpgrade?.invoke(com.example.domain.GatedFeature.THERMAL_PRINT)
                    return@OutlinedButton
                  }
                  if (Build.VERSION.SDK_INT >= 31 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                      PackageManager.PERMISSION_GRANTED
                  ) {
                    pendingThermalPayment = null
                    btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                  } else {
                    pairedDevices = EscPosThermalPrinter.getPairedDevices(context)
                    showThermalDialog = true
                  }
                },
                shape = KarobarShapes.Card,
                contentPadding = actionPad,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
              ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Thermal", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = {
                  val ewbJson = ReportsAndComplianceEngine.buildEwayBillJson(business, party, invoiceWithLines)
                  InvoicePdfGenerator.shareExportFile(
                    context = context,
                    fileName = "EWB_${inv.invoiceNumber.replace(Regex("[^A-Za-z0-9]"), "_")}.json",
                    mimeType = "application/json",
                    content = ewbJson,
                    chooserTitle = "Export NIC E-Way Bill JSON",
                  ).onFailure { onShowMessage("E-Way JSON error: ${it.message}") }
                },
                shape = KarobarShapes.Card,
                contentPadding = actionPad,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("export_eway_json_btn"),
              ) {
                Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("E-Way JSON", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
              }
            }

            if (voucherType.convertsTo != null && inv.status != "CANCELLED") {
              val targetType = VoucherType.fromCode(voucherType.convertsTo)
              val alreadyConverted = inv.status == "CONVERTED"
              Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { onConvertVoucher(inv.id, targetType.code) },
                  enabled = !alreadyConverted,
                  shape = RoundedCornerShape(12.dp),
                  contentPadding = actionPad,
                  modifier = Modifier.fillMaxWidth().testTag("convert_voucher_full_btn"),
                ) {
                  Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                  Text(
                    if (alreadyConverted) "${strings.convertedLabel} (${targetType.shortLabel})" else "Convert to ${targetType.shortLabel}",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (onConvertVoucherPartial != null && invoiceWithLines.lines.isNotEmpty()) {
                  OutlinedButton(
                    onClick = { partialConvertTarget = targetType },
                    enabled = !alreadyConverted,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = actionPad,
                    modifier = Modifier.fillMaxWidth().testTag("partial_convert_btn"),
                  ) {
                    Text(
                      strings.partialConvertLabel,
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
            if (onConvertVoucherPartial != null && inv.status != "CANCELLED" &&
              (voucherType == VoucherType.SALES_INVOICE || voucherType == VoucherType.PURCHASE)
            ) {
              val returnTarget = if (voucherType == VoucherType.SALES_INVOICE) VoucherType.CREDIT_NOTE else VoucherType.DEBIT_NOTE
              OutlinedButton(
                onClick = { partialConvertTarget = returnTarget },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("line_return_btn"),
              ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                  if (returnTarget == VoucherType.CREDIT_NOTE) "Sales Return / Credit Note (Line Qty)" else "Purchase Return / Debit Note (Line Qty)",
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      if (balanceDue > 0L && business.upiId.isNotBlank() && inv.status != "CANCELLED") {
        item {
          val upiUri =
            remember(inv.id, balanceDue, business.upiId) {
              QrAndBarcodeHelper.buildUpiPaymentUri(business.upiId, business.legalName, balanceDue, inv.invoiceNumber)
            }
          val qrBitmap = remember(upiUri) { QrAndBarcodeHelper.generateQrBitmap(upiUri, 200) }
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (qrBitmap != null) {
                Image(
                  bitmap = qrBitmap.asImageBitmap(),
                  contentDescription = "UPI QR",
                  modifier = Modifier.size(84.dp),
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Instant UPI Collection", style = MaterialTheme.typography.titleSmall)
                Text("${business.upiId} • ${GstCalculator.formatInr(balanceDue)}", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                  onClick = {
                    val res = InvoicePdfGenerator.launchUpiPayIntent(context, business.upiId, business.legalName, balanceDue, inv.invoiceNumber)
                    if (res.isFailure) onShowMessage(res.exceptionOrNull()?.message ?: "Unable to open UPI app")
                  },
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                  Text("Open UPI App")
                }
              }
            }
          }
        }
      }

      item {
        Text(
          "Line Items (${invoiceWithLines.lines.size})",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        )
      }

      items(invoiceWithLines.lines, key = { it.id }) { line ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(line.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
              Text(
                "${GstCalculator.formatQty(line.qtyMilli)} ${line.unit} × ${GstCalculator.formatInr(line.ratePaise)} • GST ${line.taxRateBps / 100}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (line.hsnSac.isNotBlank()) {
                Text(
                  "HSN/SAC: ${line.hsnSac}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (line.serialNumbersJson.isNotBlank()) {
                Text(
                  "SN/IMEI: ${line.serialNumbersJson}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            Text(GstCalculator.formatInr(line.totalPaise), style = TabularMoneyMedium, maxLines = 1, softWrap = false)
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text("GST & Tax Breakdown", style = MaterialTheme.typography.titleMedium)
            BreakdownRow("Taxable Value", GstCalculator.formatInr(inv.subtotalPaise))
            if (inv.discountPaise > 0L) {
              BreakdownRow("Discount", "-${GstCalculator.formatInr(inv.discountPaise)}")
            }
            if (inv.additionalChargesPaise > 0L) {
              BreakdownRow("Additional Charges", GstCalculator.formatInr(inv.additionalChargesPaise))
            }
            if (inv.cgstPaise > 0L) {
              BreakdownRow("CGST", GstCalculator.formatInr(inv.cgstPaise))
              BreakdownRow("SGST", GstCalculator.formatInr(inv.sgstPaise))
            }
            if (inv.igstPaise > 0L) {
              BreakdownRow("IGST", GstCalculator.formatInr(inv.igstPaise))
            }
            if (inv.tdsPaise > 0L) {
              BreakdownRow("TDS", "-${GstCalculator.formatInr(inv.tdsPaise)}")
            }
            if (inv.tcsPaise > 0L) {
              BreakdownRow("TCS", GstCalculator.formatInr(inv.tcsPaise))
            }
            if (inv.currencyCode != "INR") {
              BreakdownRow("Currency Rate", "1 ${inv.currencyCode} = ₹${inv.exchangeRateMicros / 1_000_000.0}")
            }
            if (inv.roundOffPaise != 0L) {
              BreakdownRow(
                "Round Off",
                GstCalculator.formatInr(inv.roundOffPaise, includeSign = true),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BreakdownRow("Paid", GstCalculator.formatInr(inv.paidPaise))
            Text(
              text = GstCalculator.amountInWords(inv.grandTotalPaise),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (linkedPayments.isNotEmpty()) {
        item {
          Text(
            "Linked Payments (${linkedPayments.size})",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          )
        }
        items(linkedPayments, key = { it.id }) { pay ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("${pay.paymentMode} • ${dateFmt.format(Date(pay.paymentDateMs))}", style = MaterialTheme.typography.titleSmall)
                  if (pay.paymentMode == "CHEQUE") {
                    StatusPill(
                      text = pay.chequeStatus,
                      containerColor = MaterialTheme.colorScheme.secondaryContainer,
                      contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                }
                if (pay.referenceNo.isNotBlank()) {
                  Text("Ref: ${pay.referenceNo}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(GstCalculator.formatInr(pay.amountPaise), style = TabularMoneyMedium)
                IconButton(onClick = {
                  InvoicePdfGenerator.generateAndSharePaymentReceiptPdf(context, business, pay, party)
                    .onFailure { onShowMessage("Receipt PDF error: ${it.message}") }
                }) {
                  Icon(Icons.Filled.PictureAsPdf, contentDescription = "Share Receipt PDF")
                }
                IconButton(
                  onClick = {
                    if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.THERMAL_PRINT, entitlement)) {
                      onRequestUpgrade?.invoke(com.example.domain.GatedFeature.THERMAL_PRINT)
                      return@IconButton
                    }
                    val btGranted =
                      Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                    if (!btGranted) {
                      pendingThermalPayment = pay
                      btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    } else {
                      pairedDevices = EscPosThermalPrinter.getPairedDevices(context)
                      thermalReceiptPayment = pay
                    }
                  },
                  modifier = Modifier.testTag("thermal_linked_pay_${pay.id}"),
                ) {
                  Icon(Icons.Filled.Print, contentDescription = strings.thermalPrintReceiptLabel)
                }
                if (onUpdatePayment != null) {
                  IconButton(
                    onClick = { editingLinkedPayment = pay },
                    modifier = Modifier.testTag("edit_linked_payment_${pay.id}"),
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit Payment")
                  }
                }
                if (onDeletePayment != null) {
                  IconButton(onClick = { deletingLinkedPayment = pay }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Payment", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCancelDialog) {
    AlertDialog(
      onDismissRequest = { showCancelDialog = false },
      title = { Text("Cancel ${inv.invoiceNumber}?") },
      text = {
        Text("This marks the bill as cancelled, removes it from receivables, and restores deducted item stock.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            onCancelInvoice(inv.id)
            showCancelDialog = false
          }
        ) {
          Text("Cancel Bill")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCancelDialog = false }) { Text("Keep") }
      },
    )
  }

  if (showPaymentSheet && party != null) {
    RecordPaymentBottomSheet(
      party = party,
      unpaidInvoices = listOf(invoiceWithLines),
      bankAccounts = bankAccounts,
      onDismiss = { showPaymentSheet = false },
      onSave = { invoiceId, direction, mode, amountPaise, refNo, notes ->
        onRecordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes)
        showPaymentSheet = false
        payMorphState = PayMorphState.DONE
      },
      onSaveExtended = if (onRecordPaymentFull != null) {
        { invoiceId, direction, mode, amountPaise, refNo, notes, accId, chqStatus, chqDateMs, bName ->
          onRecordPaymentFull(party, invoiceId, direction, mode, amountPaise, refNo, notes, accId, chqStatus, chqDateMs, bName)
          showPaymentSheet = false
          payMorphState = PayMorphState.DONE
        }
      } else null,
    )
  }

  if (showDeleteDialog) {
    KarobarBottomSheetDialog(
      title = "Move ${inv.invoiceNumber} to Recycle Bin?",
      onDismissRequest = { showDeleteDialog = false },
    ) {
      Text(
        "Stock will be restored and the voucher can be recovered anytime from Tools -> Recycle Bin.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      OutlinedButton(
        onClick = { showDeleteDialog = false },
        modifier = Modifier.fillMaxWidth(),
      ) { Text("Cancel") }
      Button(
        onClick = {
          showDeleteDialog = false
          onMoveToRecycleBin(inv.id)
          onBack()
        },
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
        modifier = Modifier.fillMaxWidth(),
      ) { Text("Move to Bin") }
    }
  }

  if (showShareConfigSheet) {
    ModalBottomSheet(
      onDismissRequest = { showShareConfigSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Share & PDF Field Options", style = MaterialTheme.typography.titleMedium)
        Text(
          "Toggle fields before sharing this ${voucherType.label} PDF.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        listOf(
          Triple("Show HSN / SAC Code", renderOptHsn) { v: Boolean -> renderOptHsn = v },
          Triple("Show Bank & UPI Details", renderOptBank) { v: Boolean -> renderOptBank = v },
          Triple("Show Authorised Signature", renderOptSign) { v: Boolean -> renderOptSign = v },
          Triple("Show Free Qty Column", renderOptFreeQty) { v: Boolean -> renderOptFreeQty = v },
          Triple("Include Party Balance Due", renderOptBal) { v: Boolean -> renderOptBal = v },
          Triple("Include Custom Header", renderOptHeader) { v: Boolean -> renderOptHeader = v },
          Triple("Include Custom Footer", renderOptFooter) { v: Boolean -> renderOptFooter = v },
        ).forEach { (label, checked, onChange) ->
          FullRowToggleItem(
            label = label,
            checked = checked,
            onCheckedChange = onChange,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = {
              showShareConfigSheet = false
              val opts = invoiceRenderOptions.copy(
                showHsn = renderOptHsn,
                showBank = renderOptBank,
                showSignature = renderOptSign,
                showFreeQty = renderOptFreeQty,
                includeBalanceDue = renderOptBal,
                headerEnabledOverride = renderOptHeader,
                footerEnabledOverride = renderOptFooter,
              )
              val file = runCatching {
                InvoicePdfGenerator.generatePdfFile(
                  context = context,
                  business = business,
                  party = party,
                  invoiceWithLines = invoiceWithLines,
                  theme = InvoiceTheme.fromId(resolvedCustom.themeId),
                  thermalWidthMm = printerPaperWidthMm,
                  options = opts,
                )
              }.getOrNull()
              viewingPdfState = Triple(file, business, opts)
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("view_custom_pdf_btn"),
          ) {
            Text("View Preview", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          Button(
            onClick = {
              showShareConfigSheet = false
              val opts = invoiceRenderOptions.copy(
                showHsn = renderOptHsn,
                showBank = renderOptBank,
                showSignature = renderOptSign,
                showFreeQty = renderOptFreeQty,
                includeBalanceDue = renderOptBal,
                headerEnabledOverride = renderOptHeader,
                footerEnabledOverride = renderOptFooter,
              )
              val res =
                InvoicePdfGenerator.generateAndShareInvoice(
                  context = context,
                  business = business,
                  party = party,
                  invoiceWithLines = invoiceWithLines,
                  thermalWidthMm = printerPaperWidthMm,
                  options = opts,
                )
              if (res.isFailure) {
                onShowMessage("Unable to generate PDF: ${res.exceptionOrNull()?.message}")
              } else {
                onPdfShared?.invoke()
              }
            },
            modifier = Modifier.weight(1f).testTag("share_custom_pdf_btn"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("Share Custom PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  if (showThemePicker) {
    InvoiceThemePickerSheet(
      currentThemeId = resolvedCustom.themeId,
      currentColorHex = resolvedCustom.themeColorHex,
      business = business,
      invoiceWithLines = invoiceWithLines,
      party = party,
      renderOptions = invoiceRenderOptions,
      thermalWidthMm = printerPaperWidthMm,
      entitlement = entitlement,
      onRequestUpgrade = { feat ->
        showThemePicker = false
        onRequestUpgrade?.invoke(feat)
      },
      onDismiss = { showThemePicker = false },
      onSelect = { tid, colorHex ->
        showThemePicker = false
        val themedBiz = business.copy(selectedThemeId = tid, themeColorHex = colorHex)
        val file = runCatching {
          InvoicePdfGenerator.generatePdfFile(
            context = context,
            business = themedBiz,
            party = party,
            invoiceWithLines = invoiceWithLines,
            theme = InvoiceTheme.fromId(tid),
            thermalWidthMm = printerPaperWidthMm,
            options = invoiceRenderOptions,
          )
        }.getOrNull()
        viewingPdfState = Triple(file, themedBiz, invoiceRenderOptions)
      },
    )
  }

  viewingPdfState?.let { (pdfFile, viewBiz, viewOpts) ->
    InvoicePdfViewerDialog(
      pdfFile = pdfFile,
      business = viewBiz,
      party = party,
      invoiceWithLines = invoiceWithLines,
      options = viewOpts,
      thermalWidthMm = printerPaperWidthMm,
      onDismiss = { viewingPdfState = null },
      onShowMessage = onShowMessage,
    )
  }

  if (showThermalDialog) {
    var showPreview by remember { mutableStateOf(false) }
    val previewText = remember(business, invoiceWithLines, printerPaperWidthMm) {
      val raw = EscPosThermalPrinter.buildReceiptBytes(business, invoiceWithLines, printerPaperWidthMm, includeRasterImages = false)
      String(raw.filter { it >= 32 || it == 10.toByte() }.toByteArray(), Charsets.US_ASCII)
    }
    AlertDialog(
      onDismissRequest = { showThermalDialog = false },
      title = { Text("Bluetooth Thermal Print (${printerPaperWidthMm}mm)") },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (showPreview) "Receipt Layout Preview" else "Select Printer", style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { showPreview = !showPreview }) {
              Text(if (showPreview) "Hide Preview" else "Preview Text")
            }
          }
          if (showPreview) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            ) {
              Text(
                text = previewText,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth().padding(10.dp),
              )
            }
          } else if (pairedDevices.isEmpty()) {
            Text("No paired Bluetooth printers found. Pair your thermal printer in Android Bluetooth settings first.")
          } else {
            val savedDevice = pairedDevices.firstOrNull { it.address.equals(savedPrinterMac, ignoreCase = true) }
            if (savedDevice != null) {
              Button(
                onClick = {
                  showThermalDialog = false
                  scope.launch {
                    val bytes = EscPosThermalPrinter.buildReceiptBytes(business, invoiceWithLines, printerPaperWidthMm)
                    val res = EscPosThermalPrinter.printBytes(savedDevice, bytes)
                    onShowMessage(if (res.isSuccess) "Printed to saved printer" else "Print failed: ${res.exceptionOrNull()?.message}")
                  }
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                @Suppress("MissingPermission")
                val sName = savedDevice.name ?: savedDevice.address
                Text("Print to Saved ($sName)")
              }
            }
            Text("Tap a paired printer to send ESC/POS receipt:")
            pairedDevices.forEach { dev ->
              @Suppress("MissingPermission")
              val name = dev.name ?: dev.address
              Surface(
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().clickable {
                  showThermalDialog = false
                  scope.launch {
                    val bytes = EscPosThermalPrinter.buildReceiptBytes(business, invoiceWithLines, printerPaperWidthMm)
                    val res = EscPosThermalPrinter.printBytes(dev, bytes)
                    onShowMessage(if (res.isSuccess) "Sent to printer $name" else "Print failed: ${res.exceptionOrNull()?.message}")
                  }
                },
              ) {
                Text(name, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.titleSmall)
              }
            }
          }
        }
      },
      confirmButton = { TextButton(onClick = { showThermalDialog = false }) { Text("Close") } },
    )
  }

  thermalReceiptPayment?.let { targetPay ->
    ThermalPaymentReceiptDialog(
      business = business,
      payment = targetPay,
      party = party,
      invoiceNumber = inv.invoiceNumber,
      paperWidthMm = printerPaperWidthMm,
      pairedDevices = pairedDevices,
      savedPrinterMac = preferredPrinterMac,
      onDismiss = { thermalReceiptPayment = null },
      onPrint = { device ->
        preferredPrinterMac = device.address
        thermalReceiptPayment = null
        scope.launch {
          val bytes = EscPosThermalPrinter.buildPaymentReceiptBytes(business, targetPay, party, printerPaperWidthMm)
          val res = EscPosThermalPrinter.printBytes(device, bytes)
          onShowMessage(
            if (res.isSuccess) "Payment receipt sent to printer"
            else "Print failed: ${res.exceptionOrNull()?.message}",
          )
        }
      },
    )
  }

  if (showBtPermissionDialog) {
    AlertDialog(
      onDismissRequest = { showBtPermissionDialog = false },
      title = { Text("Bluetooth Permission Required") },
      text = { Text("Nearby Devices / Bluetooth permission is needed to find paired ESC/POS thermal printers. Open App Settings to enable it or share the PDF instead.") },
      confirmButton = {
        Button(onClick = {
          showBtPermissionDialog = false
          com.example.ui.components.openAppPermissionSettings(context)
        }) { Text("App Settings") }
      },
      dismissButton = {
        TextButton(onClick = { showBtPermissionDialog = false }) { Text("Cancel") }
      },
    )
  }

  deletingLinkedPayment?.let { targetPay ->
    AlertDialog(
      onDismissRequest = { deletingLinkedPayment = null },
      title = { Text("Reverse Payment?") },
      text = { Text("Delete ${GstCalculator.formatInr(targetPay.amountPaise)} (${targetPay.paymentMode}) and restore balance due on ${inv.invoiceNumber}?") },
      confirmButton = {
        Button(onClick = {
          onDeletePayment?.invoke(targetPay)
          deletingLinkedPayment = null
        }) { Text("Delete") }
      },
      dismissButton = { TextButton(onClick = { deletingLinkedPayment = null }) { Text("Cancel") } },
    )
  }

  editingLinkedPayment?.let { targetPay ->
    var amtText by remember(targetPay.id) { mutableStateOf(GstCalculator.paiseToPlainRupees(targetPay.amountPaise)) }
    var mode by remember(targetPay.id) { mutableStateOf(targetPay.paymentMode) }
    var refNo by remember(targetPay.id) { mutableStateOf(targetPay.referenceNo) }
    var noteText by remember(targetPay.id) { mutableStateOf(targetPay.notes) }
    AlertDialog(
      onDismissRequest = { editingLinkedPayment = null },
      title = { Text("Edit Linked Payment") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = amtText,
            onValueChange = { amtText = it },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_linked_pay_amount"),
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf("CASH", "UPI", "BANK", "CHEQUE", "CARD").forEach { m ->
              FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
            }
          }
          OutlinedTextField(
            value = refNo,
            onValueChange = { refNo = it },
            label = { Text("Reference #") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text("Notes") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val newAmt = GstCalculator.parseRupeesToPaise(amtText)
            if (newAmt > 0L) {
              onUpdatePayment?.invoke(targetPay, newAmt, mode, refNo, noteText, targetPay.discountPaise)
              editingLinkedPayment = null
            }
          },
          modifier = Modifier.testTag("save_linked_pay_edit_btn"),
        ) { Text("Update") }
      },
      dismissButton = { TextButton(onClick = { editingLinkedPayment = null }) { Text("Cancel") } },
    )
  }

  partialConvertTarget?.let { targetVt ->
    val lineQtyStates =
      remember(inv.id, targetVt) {
        androidx.compose.runtime.mutableStateMapOf<String, String>().apply {
          invoiceWithLines.lines.forEach { l ->
            this[l.id] = GstCalculator.formatQty(l.qtyMilli)
          }
        }
      }
    var returnReason by remember(inv.id, targetVt) {
      mutableStateOf(
        if (targetVt == VoucherType.CREDIT_NOTE || targetVt == VoucherType.DEBIT_NOTE) "01-Sales/Purchase Return"
        else ""
      )
    }
    AlertDialog(
      onDismissRequest = { partialConvertTarget = null },
      title = { Text("${targetVt.shortLabel}: Select Line Quantities") },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (targetVt == VoucherType.CREDIT_NOTE || targetVt == VoucherType.DEBIT_NOTE) {
            Text("GST Return Reason Code", style = MaterialTheme.typography.labelMedium)
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf(
                "01-Sales/Purchase Return",
                "02-Post Sale Discount",
                "03-Deficiency in Services",
                "04-Correction in Invoice",
              ).forEach { reason ->
                FilterChip(
                  selected = returnReason == reason,
                  onClick = { returnReason = reason },
                  label = { Text(reason) },
                )
              }
            }
          }
          invoiceWithLines.lines.forEach { l ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(l.name, style = MaterialTheme.typography.titleSmall)
                Text("Max: ${GstCalculator.formatQty(l.qtyMilli)} ${l.unit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              OutlinedTextField(
                value = lineQtyStates[l.id].orEmpty(),
                onValueChange = { lineQtyStates[l.id] = it },
                label = { Text("Qty") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.widthIn(max = 96.dp).testTag("partial_qty_${l.id}"),
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val selected =
              invoiceWithLines.lines.mapNotNull { l ->
                val rawQty = GstCalculator.parseQtyToMilli(lineQtyStates[l.id].orEmpty())
                val qty = rawQty.coerceIn(0L, l.qtyMilli)
                if (qty <= 0L) null
                else {
                  val ratioDiscount = if (l.qtyMilli > 0L) (l.discountPaise * qty) / l.qtyMilli else 0L
                  InvoiceLineInput(
                    itemId = l.itemId,
                    name = l.name,
                    hsnSac = l.hsnSac,
                    unit = l.unit,
                    qtyMilli = qty,
                    ratePaise = l.ratePaise,
                    discountPaise = ratioDiscount,
                    taxRateBps = l.taxRateBps,
                    taxInclusive = false,
                    batchNo = l.batchNo,
                    godownId = l.godownId,
                  )
                }
              }
            onConvertVoucherPartial?.invoke(inv.id, targetVt, selected, returnReason)
            partialConvertTarget = null
          },
          modifier = Modifier.testTag("confirm_partial_convert_btn"),
        ) { Text("Create ${targetVt.shortLabel}") }
      },
      dismissButton = { TextButton(onClick = { partialConvertTarget = null }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun ThermalPaymentReceiptDialog(
  business: BusinessEntity,
  payment: PaymentEntity,
  party: PartyEntity?,
  invoiceNumber: String,
  paperWidthMm: Int,
  pairedDevices: List<BluetoothDevice>,
  savedPrinterMac: String,
  onDismiss: () -> Unit,
  onPrint: (BluetoothDevice) -> Unit,
) {
  var selectedMac by remember(pairedDevices, savedPrinterMac) {
    mutableStateOf(
      pairedDevices.firstOrNull { it.address.equals(savedPrinterMac, ignoreCase = true) }?.address
        ?: pairedDevices.firstOrNull()?.address.orEmpty(),
    )
  }
  val selectedDevice = pairedDevices.firstOrNull { it.address.equals(selectedMac, ignoreCase = true) }
  val previewText = remember(business, payment, party, invoiceNumber, paperWidthMm) {
    val cols = if (paperWidthMm <= 58) 32 else 48
    val sep = "-".repeat(cols)
    val df = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.ENGLISH)
    val lines = mutableListOf<String>()
    fun center(text: String) {
      val trimmed = text.take(cols)
      val pad = ((cols - trimmed.length) / 2).coerceAtLeast(0)
      lines += " ".repeat(pad) + trimmed
    }
    fun twoCol(left: String, right: String) {
      val r = right.take(cols / 2)
      val maxL = (cols - r.length - 1).coerceAtLeast(1)
      val l = left.take(maxL)
      val spaces = (cols - l.length - r.length).coerceAtLeast(1)
      lines += l + " ".repeat(spaces) + r
    }
    center(business.legalName)
    if (business.phone.isNotBlank()) center("Ph: ${business.phone}")
    lines += sep
    center(if (payment.direction == "IN") "PAYMENT RECEIPT" else "PAYMENT VOUCHER")
    twoCol(payment.receiptNumber.ifBlank { payment.id.take(8) }, df.format(Date(payment.paymentDateMs)))
    twoCol("Invoice #", invoiceNumber)
    lines += "Party: ${party?.name ?: payment.partyName}".take(cols)
    twoCol("Mode", "${payment.paymentMode}${if (payment.paymentMode == "CHEQUE") " (${payment.chequeStatus})" else ""}")
    if (payment.referenceNo.isNotBlank()) twoCol("Ref #", payment.referenceNo)
    if (payment.discountPaise > 0L) twoCol("Discount", GstCalculator.paiseToPlainRupees(payment.discountPaise))
    lines += sep
    twoCol(
      if (payment.direction == "IN") "AMOUNT RECEIVED" else "AMOUNT PAID",
      "Rs.${GstCalculator.paiseToPlainRupees(payment.amountPaise)}",
    )
    if (payment.notes.isNotBlank()) lines += "Notes: ${payment.notes}".take(cols)
    lines += sep
    center("Thank you!")
    lines.joinToString("\n")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Thermal Payment Receipt (${paperWidthMm}mm)") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Receipt Preview", style = MaterialTheme.typography.labelLarge)
        Surface(
          shape = RoundedCornerShape(8.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        ) {
          Text(
            text = previewText,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth().padding(10.dp),
          )
        }
        Text("Select Printer", style = MaterialTheme.typography.labelLarge)
        if (pairedDevices.isEmpty()) {
          Text(
            "No paired Bluetooth printers found. Pair your thermal printer in Android Bluetooth settings first.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          pairedDevices.forEach { dev ->
            @Suppress("MissingPermission")
            val name = dev.name ?: dev.address
            val isSelected = dev.address.equals(selectedMac, ignoreCase = true)
            val isSaved = savedPrinterMac.isNotBlank() && dev.address.equals(savedPrinterMac, ignoreCase = true)
            Surface(
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(
                width = 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
              ),
              color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
              modifier = Modifier.fillMaxWidth().clickable { selectedMac = dev.address },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                RadioButton(selected = isSelected, onClick = { selectedMac = dev.address })
                Column(modifier = Modifier.weight(1f)) {
                  Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(
                    if (isSaved) "${dev.address} • Saved" else dev.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { selectedDevice?.let(onPrint) },
        enabled = selectedDevice != null,
        modifier = Modifier.testTag("confirm_print_payment_receipt_btn"),
      ) {
        Text("Print Receipt")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
private fun BreakdownRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Text(value, style = TabularMoneyMedium, maxLines = 1, softWrap = false)
  }
}
