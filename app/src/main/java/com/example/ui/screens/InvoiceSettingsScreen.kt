package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.VoucherSequenceEntity
import com.example.domain.BusinessConfigCodec
import com.example.domain.FeatureGate
import com.example.domain.GatedFeature
import com.example.domain.InvoiceExtendedConfig
import com.example.domain.InvoiceTheme
import com.example.domain.VoucherType
import com.example.pdf.InvoiceRenderOptions
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.ActionTileRow
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.GatedLockChip
import com.example.ui.components.InvoiceBrandingCustomizationSection
import com.example.ui.components.InvoiceThemeLivePreviewCard
import java.io.File

/**
 * Dedicated Invoice Settings screen mirroring myBillBook's `VoucherThemeSettingsFragment`:
 * live mini-invoice preview, theme selector, accent color swatches, prefixes, columns, T&C.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceSettingsScreen(
  business: BusinessEntity?,
  initialShowHsn: Boolean,
  initialShowBank: Boolean,
  initialShowSignature: Boolean,
  initialShowFreeQty: Boolean,
  onSaveSettings: (
    prefix: String,
    terms: String,
    showHsn: Boolean,
    showBank: Boolean,
    showSignature: Boolean,
    showFreeQty: Boolean,
    themeId: String,
    themeColorHex: String,
  ) -> Unit,
  onOpenSignaturePad: () -> Unit,
  onBack: () -> Unit,
  voucherSequences: List<VoucherSequenceEntity> = emptyList(),
  onSaveVoucherPrefix: ((VoucherType, String, Long) -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
  onSaveSettingsWithConfig: ((
    prefix: String,
    terms: String,
    showHsn: Boolean,
    showBank: Boolean,
    showSignature: Boolean,
    showFreeQty: Boolean,
    themeId: String,
    themeColorHex: String,
    invoiceSettingsJson: String,
  ) -> Unit)? = null,
  onSaveSignaturePath: ((String) -> Unit)? = null,
  onShowMessage: (String) -> Unit = {},
  onSaveTermsTemplate: ((com.example.domain.TermsTemplateItem) -> Unit)? = null,
  onDeleteTermsTemplate: ((String) -> Unit)? = null,
  onSetDefaultTermsTemplate: ((String, String) -> Unit)? = null,
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((com.example.domain.GatedFeature) -> Unit)? = null,
  showKarobarFooter: Boolean = false,
) {
  val context = LocalContext.current
  val initialExt = remember(business?.invoiceSettingsJson) {
    BusinessConfigCodec.parseInvoiceConfig(business?.invoiceSettingsJson.orEmpty())
  }
  var prefix by remember(business) { mutableStateOf(business?.invoicePrefix ?: "INV") }
  var terms by remember(business) { mutableStateOf(business?.termsAndConditions ?: "") }
  var selectedThemeId by remember(business) { mutableStateOf(business?.selectedThemeId ?: InvoiceTheme.BILLBOOK.id) }
  var selectedColorHex by remember(business) { mutableStateOf(business?.themeColorHex ?: "#4C3CCE") }
  var showHsn by remember(initialShowHsn) { mutableStateOf(initialShowHsn) }
  var showBank by remember(initialShowBank) { mutableStateOf(initialShowBank) }
  var showSignature by remember(initialShowSignature) { mutableStateOf(initialShowSignature) }
  var showFreeQty by remember(initialShowFreeQty) { mutableStateOf(initialShowFreeQty) }
  var col1 by remember(initialExt) { mutableStateOf(initialExt.customColumnHeaders.getOrElse(0) { "" }) }
  var col2 by remember(initialExt) { mutableStateOf(initialExt.customColumnHeaders.getOrElse(1) { "" }) }
  var col3 by remember(initialExt) { mutableStateOf(initialExt.customColumnHeaders.getOrElse(2) { "" }) }
  var copyLabel by remember(initialExt) { mutableStateOf(initialExt.invoiceCopyLabel) }
  var posAutoPrint by remember(initialExt) { mutableStateOf(initialExt.posAutoPrint) }
  var useAppLanguageOnPdf by remember(initialExt) { mutableStateOf(initialExt.useAppLanguageOnPdf) }
  var headerEnabled by remember(initialExt) { mutableStateOf(initialExt.customHeaderEnabled) }
  var headerText by remember(initialExt) { mutableStateOf(initialExt.customHeaderText) }
  var headerImagePath by remember(initialExt) { mutableStateOf(initialExt.customHeaderImagePath) }
  var footerEnabled by remember(initialExt) { mutableStateOf(initialExt.customFooterEnabled) }
  var footerText by remember(initialExt) { mutableStateOf(initialExt.customFooterText) }
  var footerImagePath by remember(initialExt) { mutableStateOf(initialExt.customFooterImagePath) }
  var sigPath by remember(business?.signaturePath) { mutableStateOf(business?.signaturePath.orEmpty()) }
  var signatureMode by remember(initialExt) { mutableStateOf(initialExt.signatureMode) }
  var typedSigText by remember(initialExt) { mutableStateOf(initialExt.typedSignatureText) }
  var typedSigStyle by remember(initialExt) { mutableStateOf(initialExt.typedSignatureStyle.ifBlank { "classic_script" }) }
  var typedSigColorHex by remember(initialExt) { mutableStateOf(initialExt.typedSignatureColorHex.ifBlank { "#0F172A" }) }
  var showSignaturePad by remember { mutableStateOf(false) }
  var showTermsManager by remember { mutableStateOf(false) }
  var editingVoucherSeq by remember { mutableStateOf<VoucherType?>(null) }

  val paletteSwatches = listOf("#4C3CCE", "#DB631A", "#0B6A9F", "#407400", "#840BB2", "#C11111", "#111827")
  val previewExtConfig = remember(
    col1, col2, col3, copyLabel, posAutoPrint, useAppLanguageOnPdf,
    headerEnabled, headerText, headerImagePath, footerEnabled, footerText, footerImagePath,
    signatureMode, typedSigText, typedSigStyle, typedSigColorHex, initialExt.termsTemplates,
  ) {
    InvoiceExtendedConfig(
      customColumnHeaders = listOf(col1, col2, col3).map { it.trim() }.filter { it.isNotEmpty() },
      invoiceCopyLabel = copyLabel,
      posAutoPrint = posAutoPrint,
      useAppLanguageOnPdf = useAppLanguageOnPdf,
      customHeaderEnabled = headerEnabled,
      customHeaderText = headerText,
      customHeaderImagePath = headerImagePath,
      customFooterEnabled = footerEnabled,
      customFooterText = footerText,
      customFooterImagePath = footerImagePath,
      signatureMode = signatureMode,
      typedSignatureText = typedSigText,
      typedSignatureStyle = typedSigStyle,
      typedSignatureColorHex = typedSigColorHex,
      termsTemplates = initialExt.termsTemplates,
    )
  }
  val previewBusiness = remember(business, prefix, terms, selectedThemeId, selectedColorHex, sigPath, previewExtConfig) {
    (business ?: BusinessEntity(id = "preview", userId = "preview", legalName = "Karobar Traders")).copy(
      invoicePrefix = prefix.ifBlank { "INV-" },
      termsAndConditions = terms,
      selectedThemeId = selectedThemeId,
      themeColorHex = selectedColorHex,
      signaturePath = sigPath,
      invoiceSettingsJson = BusinessConfigCodec.encodeInvoiceConfig(previewExtConfig),
    )
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.invoiceSettingsTitle) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
      ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
          Button(
            onClick = {
              val encodedExt = BusinessConfigCodec.encodeInvoiceConfig(previewExtConfig)
              onSaveSignaturePath?.invoke(sigPath)
              if (onSaveSettingsWithConfig != null) {
                onSaveSettingsWithConfig(prefix, terms, showHsn, showBank, showSignature, showFreeQty, selectedThemeId, selectedColorHex, encodedExt)
              } else {
                onSaveSettings(prefix, terms, showHsn, showBank, showSignature, showFreeQty, selectedThemeId, selectedColorHex)
              }
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("save_invoice_settings_btn"),
          ) {
            Text(strings.saveSettingsLabel)
          }
        }
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("invoice_settings_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Real PDF-Consistent Live Preview Card
      item {
        InvoiceThemeLivePreviewCard(
          business = previewBusiness,
          theme = InvoiceTheme.fromId(selectedThemeId),
          colorHex = selectedColorHex,
          options = InvoiceRenderOptions(
            showHsn = showHsn,
            showBank = showBank,
            showSignature = showSignature,
            showFreeQty = showFreeQty,
            headerEnabledOverride = headerEnabled,
            headerTextOverride = headerText,
            headerImagePathOverride = headerImagePath,
            footerEnabledOverride = footerEnabled,
            footerTextOverride = footerText,
            footerImagePathOverride = footerImagePath,
            signaturePathOverride = sigPath,
            signatureModeOverride = signatureMode.ifBlank { null },
            typedSignatureTextOverride = typedSigText,
            typedSignatureStyleOverride = typedSigStyle,
            typedSignatureColorHexOverride = typedSigColorHex,
            showKarobarFooter = showKarobarFooter,
          ),
          maxPreviewHeight = 400.dp,
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }

      // Reusable Terms & Conditions Template Manager (Separate Invoice vs Quotation)
      if (onSaveTermsTemplate != null && onDeleteTermsTemplate != null && onSetDefaultTermsTemplate != null) {
        item {
          val invTplCount = initialExt.termsTemplates.count { it.docType == "INVOICE" }
          val qtTplCount = initialExt.termsTemplates.count { it.docType == "QUOTATION" }
          FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Reusable Terms & Conditions", style = MaterialTheme.typography.titleMedium)
              Text(
                "Invoice templates: $invTplCount • Quotation templates: $qtTplCount • Past issued documents remain unchanged when templates are edited.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedButton(
                onClick = { showTermsManager = true },
                modifier = Modifier.fillMaxWidth().testTag("open_terms_manager_btn"),
              ) {
                Text("Manage Invoice & Quotation Terms")
              }
            }
          }
        }
      }

      // Optional Header, Footer & Signature Upload/Draw Section
      item {
        InvoiceBrandingCustomizationSection(
          headerEnabled = headerEnabled,
          onHeaderEnabledChange = { enabled ->
            if (enabled && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.CUSTOM_BANNERS, entitlement)) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              headerEnabled = enabled
            }
          },
          headerText = headerText,
          onHeaderTextChange = { headerText = it },
          headerImagePath = headerImagePath,
          onHeaderImageChange = { path ->
            if (path.isNotBlank() && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.CUSTOM_BANNERS, entitlement)) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              headerImagePath = path
            }
          },
          footerEnabled = footerEnabled,
          onFooterEnabledChange = { enabled ->
            if (enabled && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.CUSTOM_BANNERS, entitlement)) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              footerEnabled = enabled
            }
          },
          footerText = footerText,
          onFooterTextChange = { footerText = it },
          footerImagePath = footerImagePath,
          onFooterImageChange = { path ->
            if (path.isNotBlank() && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.CUSTOM_BANNERS, entitlement)) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CUSTOM_BANNERS)
            } else {
              footerImagePath = path
            }
          },
          signaturePath = sigPath,
          onSignaturePathChange = {
            if (it.isNotBlank() && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.SIGNATURE_EMBED)
              return@InvoiceBrandingCustomizationSection
            }
            sigPath = it
            if (it.isNotBlank()) {
              showSignature = true
              signatureMode = "IMAGE"
            } else if (signatureMode == "IMAGE") {
              signatureMode = if (typedSigText.isNotBlank()) "TYPED" else ""
            }
          },
          signatureMode = signatureMode,
          typedSignatureText = typedSigText,
          typedSignatureStyle = typedSigStyle,
          typedSignatureColorHex = typedSigColorHex,
          onSaveTypedSignature = { text, styleId, colorHex ->
            if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.SIGNATURE_EMBED)
              return@InvoiceBrandingCustomizationSection
            }
            typedSigText = text
            typedSigStyle = styleId
            typedSigColorHex = colorHex
            signatureMode = "TYPED"
            showSignature = true
          },
          onClearTypedSignature = {
            typedSigText = ""
            if (signatureMode == "TYPED") signatureMode = if (sigPath.isNotBlank()) "IMAGE" else ""
          },
          onOpenSignaturePad = {
            if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)) {
              onRequestUpgrade?.invoke(com.example.domain.GatedFeature.SIGNATURE_EMBED)
            } else {
              showSignaturePad = true
            }
          },
          onShowMessage = onShowMessage,
          collapsible = false,
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }

      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.themeAccentTitle, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              paletteSwatches.forEach { hex ->
                val swatch = Color(android.graphics.Color.parseColor(hex))
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .clickable { selectedColorHex = hex },
                  contentAlignment = Alignment.Center,
                ) {
                  if (selectedColorHex == hex) {
                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color.White))
                  }
                }
              }
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              InvoiceTheme.entries.forEach { theme ->
                val isAllowed = FeatureGate.isThemeAllowed(theme.id, entitlement)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  FlobizFilterChip(
                    selected = selectedThemeId == theme.id,
                    onClick = {
                      if (isAllowed) {
                        selectedThemeId = theme.id
                      } else {
                        onRequestUpgrade?.invoke(GatedFeature.PRO_THEMES)
                        onShowMessage("${theme.displayName} is available on Plus")
                      }
                    },
                    label = theme.displayName,
                  )
                  if (!isAllowed) {
                    GatedLockChip()
                  }
                }
              }
            }
          }
        }
      }

      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.numberingTermsTitle, style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
              value = prefix,
              onValueChange = { prefix = it },
              label = { Text(strings.invoicePrefixLabel) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("invoice_prefix_input"),
            )
            OutlinedTextField(
              value = terms,
              onValueChange = { terms = it },
              label = { Text(strings.termsConditionsLabel) },
              minLines = 2,
              modifier = Modifier.fillMaxWidth().testTag("invoice_terms_input"),
            )
          }
        }
      }

      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.voucherPrefixesTitle, style = MaterialTheme.typography.titleMedium)
            Text(
              "Customise starting number and FY prefix per voucher type.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            VoucherType.entries.forEach { vt ->
              val seq = voucherSequences.firstOrNull { it.voucherType == vt.code }
              val curPrefix =
                when {
                  seq != null && seq.prefix.isNotBlank() -> seq.prefix
                  vt == VoucherType.SALES_INVOICE -> prefix.ifBlank { vt.defaultPrefix }
                  else -> vt.defaultPrefix
                }
              val curNext =
                seq?.nextSeq
                  ?: if (vt == VoucherType.SALES_INVOICE) (business?.nextInvoiceNumber ?: 1L) else 1L
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(vt.label, style = MaterialTheme.typography.titleSmall)
                  Text(
                    "Prefix: $curPrefix • Next #: $curNext",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                IconButton(
                  onClick = { editingVoucherSeq = vt },
                  modifier = Modifier.testTag("edit_prefix_${vt.code}"),
                ) {
                  Icon(Icons.Filled.Edit, contentDescription = "Edit ${vt.label} series")
                }
              }
            }
          }
        }
      }

      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          ActionTileRow(
            icon = Icons.Filled.Tag,
            title = "Show HSN / SAC Column",
            subtitle = "Print HSN/SAC compliance codes on tax invoices",
            checked = showHsn,
            onCheckedChange = { showHsn = it },
            showDivider = true,
          )
          ActionTileRow(
            icon = Icons.Filled.Receipt,
            title = "Show Free Quantity Column",
            subtitle = "Display scheme/bonus qty separately on bills",
            checked = showFreeQty,
            onCheckedChange = { showFreeQty = it },
            showDivider = true,
          )
          ActionTileRow(
            icon = Icons.Filled.AccountBalance,
            title = "Show Bank & UPI Payment QR",
            subtitle = "Render UPI QR and bank account block on PDF",
            checked = showBank,
            onCheckedChange = { showBank = it },
            showDivider = true,
          )
          ActionTileRow(
            icon = Icons.Filled.Draw,
            title = "Show Signature Block",
            subtitle = "Tap below to draw or update your signature stamp",
            checked = showSignature,
            onCheckedChange = { showSignature = it },
            onClick = onOpenSignaturePad,
          )
        }
      }

      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.ViewColumn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(strings.customColumnsTitle, style = MaterialTheme.typography.titleMedium)
            }
            Text(
              "Define up to 3 custom item columns printed on PDF invoices (e.g. Size, IMEI, Warranty).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
              value = col1,
              onValueChange = { col1 = it.take(24) },
              label = { Text("Custom Column 1 Header") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("custom_col_1_input"),
            )
            OutlinedTextField(
              value = col2,
              onValueChange = { col2 = it.take(24) },
              label = { Text("Custom Column 2 Header") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("custom_col_2_input"),
            )
            OutlinedTextField(
              value = col3,
              onValueChange = { col3 = it.take(24) },
              label = { Text("Custom Column 3 Header") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("custom_col_3_input"),
            )
            Text("PDF Copy Badge", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(
                "Original for Recipient" to "Original for Recipient",
                "Duplicate for Transporter" to "Duplicate for Transporter",
                "Triplicate for Supplier" to "Triplicate for Supplier",
              ).forEach { (code, label) ->
                FlobizFilterChip(
                  label = label,
                  selected = copyLabel == code,
                  onClick = { copyLabel = code },
                )
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("POS Auto-Open Print Dialog", style = MaterialTheme.typography.titleSmall)
                Text("Open thermal/PDF print chooser right after POS Save & Print", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Switch(checked = posAutoPrint, onCheckedChange = { posAutoPrint = it })
            }
            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(strings.useAppLangPdfLabel, style = MaterialTheme.typography.titleSmall)
                Text("Translate PDF invoice headings into selected app language", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Switch(
                checked = useAppLanguageOnPdf,
                onCheckedChange = { useAppLanguageOnPdf = it },
                modifier = Modifier.testTag("use_app_lang_pdf_switch"),
              )
            }
          }
        }
      }
    }
  }

  editingVoucherSeq?.let { vt ->
    val existing = voucherSequences.firstOrNull { it.voucherType == vt.code }
    var pfx by remember(vt, existing) {
      mutableStateOf(
        existing?.prefix?.ifBlank { vt.defaultPrefix }
          ?: if (vt == VoucherType.SALES_INVOICE) prefix else vt.defaultPrefix
      )
    }
    var seqText by remember(vt, existing) {
      mutableStateOf(
        (existing?.nextSeq
          ?: if (vt == VoucherType.SALES_INVOICE) (business?.nextInvoiceNumber ?: 1L) else 1L).toString()
      )
    }
    AlertDialog(
      onDismissRequest = { editingVoucherSeq = null },
      title = { Text("${vt.label} Prefix & Series") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = pfx,
            onValueChange = { pfx = it.take(16) },
            label = { Text("Prefix (e.g. QTN-25-)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("voucher_prefix_dialog_input"),
          )
          OutlinedTextField(
            value = seqText,
            onValueChange = { s -> seqText = s.filter { ch -> ch.isDigit() } },
            label = { Text("Next Sequence Number") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("voucher_seq_dialog_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val nextSeq = seqText.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
            if (vt == VoucherType.SALES_INVOICE && pfx.isNotBlank()) {
              prefix = pfx.trim()
            }
            onSaveVoucherPrefix?.invoke(vt, pfx.trim().ifBlank { vt.defaultPrefix }, nextSeq)
            editingVoucherSeq = null
          },
          modifier = Modifier.testTag("save_voucher_prefix_btn"),
        ) {
          Text(strings.saveLabel)
        }
      },
      dismissButton = {
        TextButton(onClick = { editingVoucherSeq = null }) { Text(strings.cancelLabel) }
      },
    )
  }

  if (showTermsManager && onSaveTermsTemplate != null && onDeleteTermsTemplate != null && onSetDefaultTermsTemplate != null) {
    com.example.ui.components.TermsTemplatesManagerSheet(
      templates = initialExt.termsTemplates,
      onDismiss = { showTermsManager = false },
      onSaveTemplate = onSaveTermsTemplate,
      onDeleteTemplate = onDeleteTermsTemplate,
      onSetDefault = onSetDefaultTermsTemplate,
    )
  }

  if (showSignaturePad) {
    val outFile = remember(business?.id) { File(context.filesDir, "branding/sig_${business?.id ?: "default"}.png") }
    SignaturePadSheet(
      outputFile = outFile,
      onDismiss = { showSignaturePad = false },
      onSaved = { path ->
        sigPath = path
        signatureMode = "IMAGE"
        showSignature = true
        onSaveSignaturePath?.invoke(path)
        showSignaturePad = false
      },
    )
  }
}
