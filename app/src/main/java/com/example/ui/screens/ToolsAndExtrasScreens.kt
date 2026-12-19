package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.domain.InvoiceTheme
import com.example.pdf.InvoiceRenderOptions
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.FlobizFilterChip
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
) {
  val cards =
    buildList {
      add(ToolEntry(strings.posCounterLabel, "Fast retail counter checkout with quick items & UPI", Icons.Filled.PointOfSale, onOpenPosCounter))
      add(ToolEntry(strings.reports, "P&L, Balance Sheet, GSTR-1/2/3B, HSN, Ageing, Excel & Tally", Icons.Filled.Assessment, onOpenReports))
      if (staffRole.canViewFinancialReports) {
        add(ToolEntry(strings.caExportPackTitle, strings.caExportPackSubtitle, Icons.Filled.Assessment, onOpenCaExport))
        add(ToolEntry(strings.cashAndBank, "Accounts, Loans, IFSC lookup, CSV Recon & Cheques", Icons.Filled.AccountBalance, onOpenCashBank))
      }
      if (staffRole.canRecordPaymentsAndExpenses) {
        add(ToolEntry(strings.expenses, "Categorized expenses with GST ITC & account link", Icons.Filled.Receipt, onOpenExpenses))
      }
      add(ToolEntry(strings.godowns, "Multi-warehouse stock & movement timeline", Icons.Filled.Warehouse, onOpenGodowns))
      if (staffRole.canCreateOrEditVouchers) {
        add(ToolEntry(strings.recurringBillsLabel, "Automated Daily, Weekly & Monthly bill schedules", Icons.Filled.EventRepeat, onOpenRecurring))
        add(ToolEntry(strings.scanBill, "Extract GSTIN, bill # & items from photo", Icons.Filled.DocumentScanner, onOpenOcrScan))
      }
      add(ToolEntry(strings.bulkPaymentRemindersTitle, strings.bulkPaymentRemindersSubtitle, Icons.Filled.Campaign, onOpenBulkReminders))
      add(ToolEntry(strings.businessCardLabel, "Digital visiting card & festival greetings with UPI QR", Icons.Filled.Badge, onOpenBusinessCard))
      add(ToolEntry(strings.productCatalogueLabel, "Generate & share item price catalogue PDF", Icons.AutoMirrored.Filled.MenuBook, onShareCataloguePdf))
      if (staffRole.canManageStaff) {
        add(ToolEntry("${strings.staffAndRolesLabel} ($staffRoleLabel)", "Multi-user PIN roles & tamper-evident audit log", Icons.Filled.Groups, onOpenStaffAndAudit))
        add(ToolEntry(strings.staffAttendanceTitle, strings.staffAttendanceSubtitle, Icons.Filled.Badge, onOpenStaffAttendance))
      }
      add(ToolEntry(strings.loyaltyTitle, strings.loyaltySubtitle, Icons.Filled.CardGiftcard, onOpenLoyalty))
      add(ToolEntry(strings.gstFinderTitle, strings.gstFinderSubtitle, Icons.Filled.Percent, onOpenGstFinder))
      if (staffRole.canManageBusinessSettings) {
        add(ToolEntry(strings.invoiceSettingsTitle, strings.invoiceSettingsSubtitle, Icons.Filled.Tune, onOpenInvoiceSettings))
      }
      if (staffRole.canDeleteOrReset) {
        add(ToolEntry("${strings.recycleBin} ($deletedCount)", strings.recycleBinSubtitle, Icons.Filled.RestoreFromTrash, onOpenRecycleBin))
      }
      add(ToolEntry(strings.helpAndFaqLabel, strings.helpChecklistSubtitle, Icons.AutoMirrored.Filled.HelpOutline, onOpenHelp))
      add(ToolEntry(strings.settingsTitle, "Themes, Signature, PIN Lock, FY Close, JSON Restore", Icons.Filled.Settings, onOpenSettings))
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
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
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
          )
        }
      }
    }
    items(cards) { entry ->
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().clickable { entry.onClick() },
      ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(entry.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.titleMedium)
            Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
          Text("Recycle Bin is empty.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${inv.invoiceNumber} • ${inv.partyName}", style = MaterialTheme.typography.titleSmall)
                Text("${inv.voucherType} • ${GstCalculator.formatInr(inv.grandTotalPaise)}", style = MaterialTheme.typography.bodySmall)
              }
              IconButton(onClick = { onRecover(inv.id) }) {
                Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Recover")
              }
              IconButton(onClick = { onPurge(inv.id) }) {
                Icon(Icons.Filled.DeleteForever, contentDescription = "Delete Forever")
              }
            }
          }
        }
      }
    }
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
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
) {
  var selectedTheme by remember(currentThemeId) { mutableStateOf(currentThemeId) }
  var selectedColor by remember(currentColorHex) { mutableStateOf(currentColorHex) }
  val colors = listOf("#1E3A5F", "#4C3CCE", "#0F766E", "#7C2D12", "#4338CA", "#9D174D", "#111827")
  val previewBiz = remember(business) {
    business ?: BusinessEntity(id = "preview", userId = "preview", legalName = "Karobar Traders", stateCode = "27", stateName = "Maharashtra")
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("Select Invoice Theme & Preview", style = MaterialTheme.typography.titleLarge)

        InvoiceThemeLivePreviewCard(
          business = previewBiz,
          theme = InvoiceTheme.fromId(selectedTheme),
          colorHex = selectedColor,
          options = renderOptions,
          invoiceWithLines = invoiceWithLines,
          party = party,
          thermalWidthMm = thermalWidthMm,
          maxPreviewHeight = 145.dp,
        )

        Text("All Invoice Themes (${InvoiceTheme.entries.size})", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          InvoiceTheme.entries.forEach { theme ->
            val isSelected = selectedTheme == theme.id
            val sizeTag =
              when {
                theme.isThermal -> "${thermalWidthMm}mm"
                theme.isA5 -> "A5"
                else -> "A4"
              }
            Card(
              onClick = { selectedTheme = theme.id },
              colors = CardDefaults.cardColors(
                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
              ),
              border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.testTag("theme_card_${theme.id}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                if (isSelected) {
                  Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
                Column {
                  Text(theme.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(sizeTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        }

        Text("Accent Color", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          colors.forEach { hex ->
            val c = Color(android.graphics.Color.parseColor(hex))
            Box(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(c)
                  .clickable { selectedColor = hex }
                  .padding(2.dp)
                  .testTag("theme_color_$hex"),
              contentAlignment = Alignment.Center,
            ) {
              if (selectedColor.equals(hex, ignoreCase = true)) {
                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color.White))
              }
            }
          }
        }
      }

      Button(
        onClick = { onSelect(selectedTheme, selectedColor) },
        modifier = Modifier.fillMaxWidth().testTag("apply_theme_btn"),
      ) {
        Text("Apply ${InvoiceTheme.fromId(selectedTheme).displayName} Theme", maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}
