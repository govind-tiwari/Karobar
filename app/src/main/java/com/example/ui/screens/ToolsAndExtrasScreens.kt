package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.KarobarHaptics
import com.example.ui.theme.overscrollBounce
import com.example.ui.theme.pressScaleFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.EntitlementState
import com.example.domain.FeatureGate
import com.example.domain.GatedFeature
import com.example.domain.GstCalculator
import com.example.domain.InvoiceTheme
import com.example.pdf.InvoiceRenderOptions
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.GatedLockChip
import com.example.ui.components.InvoiceThemeLivePreviewCard
import java.io.File
import java.io.FileOutputStream

import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.SupportAgent
import com.example.domain.StaffRole

@Composable
fun ToolsHubScreen(
  deletedCount: Int,
  onOpenReports: () -> Unit,
  onOpenCashBank: () -> Unit,
  onOpenExpenses: () -> Unit,
  onOpenGodowns: () -> Unit,
  onOpenRecycleBin: () -> Unit,
  onOpenOcrScan: () -> Unit,
  onOpenSettings: () -> Unit,
  contentPadding: PaddingValues,
  strings: AppStrings = AppLocalization.forLang("en"),
  onOpenPosCounter: () -> Unit = {},
  onOpenRecurring: () -> Unit = {},
  onOpenBusinessCard: () -> Unit = {},
  onShareCataloguePdf: () -> Unit = {},
  onOpenBulkReminders: () -> Unit = {},
  onOpenStaffAndAudit: () -> Unit = {},
  staffRoleLabel: String = "Admin / Owner",
  onOpenStaffAttendance: () -> Unit = onOpenStaffAndAudit,
  onOpenLoyalty: () -> Unit = {},
  onOpenGstFinder: () -> Unit = {},
  onOpenInvoiceSettings: () -> Unit = onOpenSettings,
  onOpenCaExport: () -> Unit = {},
  staffRole: StaffRole = StaffRole.ADMIN,
  onOpenHelp: () -> Unit = onOpenSettings,
  onOpenPricing: (() -> Unit)? = null,
  currentPlanBadge: String = "",
  onOpenContactSupport: () -> Unit = {},
) {
  val sections =
    buildList<Pair<String, List<ToolEntry>>> {
      add(
        "Daily Operations" to buildList {
          add(ToolEntry(strings.posCounterLabel, "Fast retail counter checkout with quick items & UPI", Icons.Filled.PointOfSale, onOpenPosCounter))
          add(ToolEntry(strings.godowns, "Multi-warehouse stock & movement timeline", Icons.Filled.Warehouse, onOpenGodowns))
          if (staffRole.canCreateOrEditVouchers) {
            add(ToolEntry(strings.recurringBillsLabel, "Automated Daily, Weekly & Monthly bill schedules", Icons.Filled.EventRepeat, onOpenRecurring))
            add(ToolEntry(strings.scanBill, "Extract GSTIN, bill # & items from photo", Icons.Filled.DocumentScanner, onOpenOcrScan))
          }
          if (staffRole.canRecordPaymentsAndExpenses) {
            add(ToolEntry(strings.expenses, "Categorized expenses with GST ITC & account link", Icons.Filled.Receipt, onOpenExpenses))
          }
        }
      )
      add(
        "Accounting & GST" to buildList {
          add(ToolEntry(strings.reports, "P&L, Balance Sheet, GSTR-1/2/3B, HSN, Ageing, Excel & Tally", Icons.Filled.Assessment, onOpenReports))
          if (staffRole.canViewFinancialReports) {
            add(ToolEntry(strings.caExportPackTitle, strings.caExportPackSubtitle, Icons.Filled.Assessment, onOpenCaExport))
            add(ToolEntry(strings.cashAndBank, "Accounts, Loans, IFSC lookup, CSV Recon & Cheques", Icons.Filled.AccountBalance, onOpenCashBank))
          }
          add(ToolEntry(strings.gstFinderTitle, strings.gstFinderSubtitle, Icons.Filled.Percent, onOpenGstFinder))
        }
      )
      add(
        "Customers & Growth" to listOf(
          ToolEntry(strings.bulkPaymentRemindersTitle, strings.bulkPaymentRemindersSubtitle, Icons.Filled.Campaign, onOpenBulkReminders),
          ToolEntry(strings.businessCardLabel, "Digital visiting card & festival greetings with UPI QR", Icons.Filled.Badge, onOpenBusinessCard),
          ToolEntry(strings.productCatalogueLabel, "Generate & share item price catalogue PDF", Icons.AutoMirrored.Filled.MenuBook, onShareCataloguePdf),
          ToolEntry(strings.loyaltyTitle, strings.loyaltySubtitle, Icons.Filled.CardGiftcard, onOpenLoyalty),
        )
      )
      add(
        "Settings, Team & Safety" to buildList {
          if (staffRole.canManageStaff) {
            add(ToolEntry("${strings.staffAndRolesLabel} ($staffRoleLabel)", "Multi-user PIN roles & tamper-evident audit log", Icons.Filled.Groups, onOpenStaffAndAudit))
            add(ToolEntry(strings.staffAttendanceTitle, strings.staffAttendanceSubtitle, Icons.Filled.Badge, onOpenStaffAttendance))
          }
          if (staffRole.canManageBusinessSettings) {
            add(ToolEntry(strings.invoiceSettingsTitle, strings.invoiceSettingsSubtitle, Icons.Filled.Tune, onOpenInvoiceSettings))
          }
          if (staffRole.canDeleteOrReset) {
            add(ToolEntry("${strings.recycleBin} ($deletedCount)", strings.recycleBinSubtitle, Icons.Filled.RestoreFromTrash, onOpenRecycleBin))
          }
          add(ToolEntry(strings.helpAndFaqLabel, strings.helpChecklistSubtitle, Icons.AutoMirrored.Filled.HelpOutline, onOpenHelp))
          add(ToolEntry(strings.support.entryTitle, strings.support.entrySubtitle, Icons.Outlined.SupportAgent, onOpenContactSupport))
          add(ToolEntry(strings.settingsTitle, "Themes, Signature, PIN Lock, FY Close, JSON Restore", Icons.Filled.Settings, onOpenSettings))
        }
      )
    }.filter { it.second.isNotEmpty() }

  LazyColumn(
    modifier = Modifier.fillMaxSize().overscrollBounce().testTag("tools_hub_list"),
    contentPadding = PaddingValues(
      top = contentPadding.calculateTopPadding() + 12.dp,
      bottom = contentPadding.calculateBottomPadding() + 92.dp,
      start = 16.dp,
      end = 16.dp,
    ),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            strings.forYouTitle,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Text(
            strings.forYouSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
          )
          if (onOpenPricing != null) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
              onClick = onOpenPricing,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth().testTag("tools_open_pricing_btn"),
            ) {
              Text(
                text = if (currentPlanBadge.isNotBlank()) "Plans & Pricing • $currentPlanBadge" else "Plans & Pricing • Plus ₹299/yr",
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
    sections.forEach { (sectionTitle, entries) ->
      item(key = "section_$sectionTitle") {
        Text(
          text = sectionTitle,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(top = 6.dp, start = 4.dp),
        )
      }
      items(entries, key = { "${sectionTitle}_${it.title}" }) { entry ->
        val haptic = LocalHapticFeedback.current
        val interactionSource = remember { MutableInteractionSource() }
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .pressScaleFeedback(interactionSource)
            .clickable(
              interactionSource = interactionSource,
              indication = LocalIndication.current,
              onClick = {
                KarobarHaptics.tap(haptic)
                entry.onClick()
              },
            ),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(entry.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
              }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(
              Icons.AutoMirrored.Filled.KeyboardArrowRight,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

private data class ToolEntry(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecycleBinScreen(
  deletedInvoices: List<InvoiceWithLines>,
  onBack: () -> Unit,
  onRecover: (String) -> Unit,
  onPurge: (String) -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  var pendingPurge by remember { mutableStateOf<InvoiceWithLines?>(null) }
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("${strings.recycleBin} (${deletedInvoices.size})") },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        top = innerPadding.calculateTopPadding() + 12.dp,
        bottom = innerPadding.calculateBottomPadding() + 24.dp,
        start = 16.dp,
        end = 16.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (deletedInvoices.isEmpty()) {
        item {
          EmptyLedgerCard(
            title = "Recycle Bin is empty",
            subtitle = "Deleted bills and quotations appear here first so you can restore them anytime before permanent removal.",
            modifier = Modifier.widthIn(max = 720.dp),
          )
        }
      } else {
        items(deletedInvoices, key = { it.invoice.id }) { item ->
          val inv = item.invoice
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${inv.invoiceNumber} • ${inv.partyName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${inv.voucherType} • ${GstCalculator.formatInr(inv.grandTotalPaise)}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              IconButton(onClick = { onRecover(inv.id) }) {
                Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Restore ${inv.invoiceNumber}", tint = MaterialTheme.colorScheme.primary)
              }
              IconButton(onClick = { pendingPurge = item }) {
                Icon(Icons.Filled.DeleteForever, contentDescription = "Delete ${inv.invoiceNumber} permanently", tint = MaterialTheme.colorScheme.error)
              }
            }
          }
        }
      }
    }
  }
  pendingPurge?.let { target ->
    val inv = target.invoice
    AlertDialog(
      onDismissRequest = { pendingPurge = null },
      title = { Text("Delete Permanently?") },
      text = {
        Text(
          "This will permanently remove ${inv.invoiceNumber} (${inv.partyName}, ${GstCalculator.formatInr(inv.grandTotalPaise)}). This action cannot be undone.",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onPurge(inv.id)
            pendingPurge = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) { Text("Delete Forever") }
      },
      dismissButton = {
        TextButton(onClick = { pendingPurge = null }) { Text("Cancel") }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignaturePadSheet(
  outputFile: File,
  onDismiss: () -> Unit,
  onSaved: (String) -> Unit,
) {
  val strokes = remember { mutableStateListOf<List<Offset>>() }
  var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Draw Business Signature", style = MaterialTheme.typography.titleLarge)
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(200.dp)
            .background(Color.White, RoundedCornerShape(14.dp))
      ) {
        Canvas(
          modifier =
            Modifier.fillMaxSize().pointerInput(Unit) {
              detectDragGestures(
                onDragStart = { offset -> currentStroke = listOf(offset) },
                onDrag = { change, _ ->
                  change.consume()
                  currentStroke = currentStroke + change.position
                },
                onDragEnd = {
                  if (currentStroke.isNotEmpty()) strokes.add(currentStroke)
                  currentStroke = emptyList()
                },
              )
            }
        ) {
          fun drawPoly(pts: List<Offset>) {
            if (pts.size < 2) return
            val p = Path().apply {
              moveTo(pts.first().x, pts.first().y)
              for (pt in pts.drop(1)) lineTo(pt.x, pt.y)
            }
            drawPath(p, color = Color.Black, style = Stroke(width = 6f, cap = StrokeCap.Round))
          }
          strokes.forEach { drawPoly(it) }
          drawPoly(currentStroke)
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { strokes.clear(); currentStroke = emptyList() }, modifier = Modifier.weight(1f)) { Text("Clear") }
        Button(
          onClick = {
            outputFile.parentFile?.mkdirs()
            val bmp = Bitmap.createBitmap(600, 220, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            canvas.drawColor(android.graphics.Color.TRANSPARENT)
            val paint = android.graphics.Paint().apply {
              color = android.graphics.Color.BLACK
              strokeWidth = 6f
              style = android.graphics.Paint.Style.STROKE
              strokeCap = android.graphics.Paint.Cap.ROUND
            }
            for (s in strokes) {
              if (s.size >= 2) {
                val path = android.graphics.Path().apply {
                  moveTo(s.first().x * 0.6f, s.first().y * 0.6f)
                  s.drop(1).forEach { lineTo(it.x * 0.6f, it.y * 0.6f) }
                }
                canvas.drawPath(path, paint)
              }
            }
            FileOutputStream(outputFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            onSaved(outputFile.absolutePath)
          },
          enabled = strokes.isNotEmpty(),
          modifier = Modifier.weight(1f),
        ) { Text("Save Signature") }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceThemePickerSheet(
  currentThemeId: String,
  currentColorHex: String,
  onDismiss: () -> Unit,
  onSelect: (themeId: String, colorHex: String) -> Unit,
  business: BusinessEntity? = null,
  invoiceWithLines: InvoiceWithLines? = null,
  party: PartyEntity? = null,
  renderOptions: InvoiceRenderOptions = InvoiceRenderOptions(),
  thermalWidthMm: Int = 80,
  entitlement: EntitlementState = EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((GatedFeature) -> Unit)? = null,
) {
  var selectedTheme by remember(currentThemeId) { mutableStateOf(currentThemeId) }
  var selectedColor by remember(currentColorHex) { mutableStateOf(currentColorHex) }
  val isSelectedThemeAllowed = FeatureGate.isThemeAllowed(selectedTheme, entitlement)
  val colors = listOf("#1E3A5F", "#4C3CCE", "#0F766E", "#7C2D12", "#4338CA", "#9D174D", "#111827")
  val previewBiz = remember(business) {
    business ?: BusinessEntity(id = "preview", userId = "preview", legalName = "Karobar Traders", stateCode = "27", stateName = "Maharashtra")
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
      val isWide = maxWidth >= 600.dp
      val isCompactHeight = maxHeight < 600.dp
      val mobilePreviewMaxH = if (isCompactHeight) 160.dp else 290.dp
      val mobileThumbH = if (isCompactHeight) 62.dp else 94.dp

      @Composable
      fun ThemeThumbnailCard(theme: InvoiceTheme, cardWidth: androidx.compose.ui.unit.Dp?) {
        val isSelected = selectedTheme == theme.id
        val sizeTag =
          when {
            theme.isThermal -> "${thermalWidthMm}mm"
            theme == InvoiceTheme.A5_LANDSCAPE -> "A5L"
            theme.isA5 -> "A5"
            else -> "A4"
          }
        val thumbBmp = remember(
          previewBiz.legalName,
          previewBiz.gstin,
          previewBiz.logoPath,
          previewBiz.signaturePath,
          theme.id,
          selectedColor,
          thermalWidthMm,
          renderOptions,
          invoiceWithLines?.invoice?.id,
          party?.id,
        ) {
          com.example.pdf.InvoicePdfGenerator.renderThemePreviewBitmap(
            business = previewBiz,
            theme = theme,
            colorHex = selectedColor,
            options = renderOptions,
            invoiceWithLines = invoiceWithLines,
            party = party,
            thermalWidthMm = thermalWidthMm,
            targetWidthPx = 220,
          )
        }
        Card(
          onClick = { selectedTheme = theme.id },
          colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
          ),
          border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = (if (cardWidth != null) Modifier.width(cardWidth) else Modifier.fillMaxWidth())
            .testTag("theme_card_${theme.id}"),
        ) {
          Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Surface(
              color = Color.White,
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(0.5.dp, Color(0xFFCBD5E1)),
              modifier = Modifier.fillMaxWidth().height(if (isWide) 118.dp else mobileThumbH),
            ) {
              Image(
                bitmap = thumbBmp.asImageBitmap(),
                contentDescription = "${theme.displayName} theme thumbnail",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(2.dp),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              if (isSelected) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(theme.displayName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(sizeTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  if (!FeatureGate.isThemeAllowed(theme.id, entitlement)) {
                    GatedLockChip()
                  }
                }
              }
            }
          }
        }
      }

      @Composable
      fun AccentSwatchRow() {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          colors.forEach { hex ->
            val c = Color(android.graphics.Color.parseColor(hex))
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clickable { selectedColor = hex }
                .testTag("theme_color_$hex"),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(c)
                  .padding(2.dp),
                contentAlignment = Alignment.Center,
              ) {
                if (selectedColor.equals(hex, ignoreCase = true)) {
                  Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color.White))
                }
              }
            }
          }
        }
      }

      if (isWide) {
        // Tablet / Desktop side-by-side workspace: large invoice focus + visual theme grid
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 680.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Select Invoice Theme & Live Preview", style = MaterialTheme.typography.titleLarge)
          Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(modifier = Modifier.weight(1.3f).fillMaxHeight()) {
              InvoiceThemeLivePreviewCard(
                business = previewBiz,
                theme = InvoiceTheme.fromId(selectedTheme),
                colorHex = selectedColor,
                options = renderOptions,
                invoiceWithLines = invoiceWithLines,
                party = party,
                thermalWidthMm = thermalWidthMm,
                maxPreviewHeight = 520.dp,
                modifier = Modifier.fillMaxSize(),
              )
              if (!isSelectedThemeAllowed) {
                Box(
                  modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                ) {
                  GatedLockChip()
                }
              }
            }
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
              if (FeatureGate.isThemeAllowed(InvoiceTheme.LUXURY.id, entitlement)) "All Invoice Themes (${InvoiceTheme.entries.size} Unlocked)"
              else "All Invoice Themes (3 Free • 8 Plus)",
              style = MaterialTheme.typography.labelLarge,
            )
              LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                items(InvoiceTheme.entries) { t ->
                  ThemeThumbnailCard(t, cardWidth = null)
                }
              }
              Text("Accent Color", style = MaterialTheme.typography.labelLarge)
              AccentSwatchRow()
              Button(
                onClick = {
                  if (isSelectedThemeAllowed) {
                    onSelect(selectedTheme, selectedColor)
                  } else {
                    onRequestUpgrade?.invoke(GatedFeature.PRO_THEMES)
                  }
                },
                modifier = Modifier.fillMaxWidth().testTag("apply_theme_btn"),
              ) {
                Text(
                  if (isSelectedThemeAllowed) "Apply ${InvoiceTheme.fromId(selectedTheme).displayName} Theme"
                  else "Unlock ${InvoiceTheme.fromId(selectedTheme).displayName} (Plus)",
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      } else {
        // Mobile layout: clear readable preview + real visual theme thumbnails + accessible controls
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("Select Invoice Theme & Preview", style = MaterialTheme.typography.titleLarge)

            Box(modifier = Modifier.fillMaxWidth()) {
              InvoiceThemeLivePreviewCard(
                business = previewBiz,
                theme = InvoiceTheme.fromId(selectedTheme),
                colorHex = selectedColor,
                options = renderOptions,
                invoiceWithLines = invoiceWithLines,
                party = party,
                thermalWidthMm = thermalWidthMm,
                maxPreviewHeight = mobilePreviewMaxH,
              )
              if (!isSelectedThemeAllowed) {
                Box(
                  modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                ) {
                  GatedLockChip()
                }
              }
            }

            Text(
              if (FeatureGate.isThemeAllowed(InvoiceTheme.LUXURY.id, entitlement)) "All Invoice Themes (${InvoiceTheme.entries.size} Unlocked)"
              else "All Invoice Themes (3 Free • 8 Plus)",
              style = MaterialTheme.typography.labelLarge,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              InvoiceTheme.entries.forEach { theme ->
                ThemeThumbnailCard(theme, cardWidth = 112.dp)
              }
            }

            Text("Accent Color", style = MaterialTheme.typography.labelLarge)
            AccentSwatchRow()
          }

          Button(
            onClick = {
              if (isSelectedThemeAllowed) {
                onSelect(selectedTheme, selectedColor)
              } else {
                onRequestUpgrade?.invoke(GatedFeature.PRO_THEMES)
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("apply_theme_btn"),
          ) {
            Text(
              if (isSelectedThemeAllowed) "Apply ${InvoiceTheme.fromId(selectedTheme).displayName} Theme"
              else "Unlock ${InvoiceTheme.fromId(selectedTheme).displayName} (Plus)",
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
        }
      }
    }
  }
}
