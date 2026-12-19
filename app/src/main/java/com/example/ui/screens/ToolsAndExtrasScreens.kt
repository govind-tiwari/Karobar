package com.example.ui.screens

import android.graphics.Bitmap
import android.view.SoundEffectConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.InvoiceWithLines
import com.example.domain.GstCalculator
import com.example.domain.InvoiceTheme
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.theme.TabularMoneyLarge
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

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
  onOpenCalculator: () -> Unit,
  onOpenRecycleBin: () -> Unit,
  onOpenVoiceBill: () -> Unit,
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
        add(ToolEntry("CA & Auditor Export Pack", "One-click GSTR-1, GSTR-3B, Daybook & Ledger ZIP for CA", Icons.Filled.Assessment, onOpenCaExport))
        add(ToolEntry(strings.cashAndBank, "Accounts, Loans, IFSC lookup, CSV Recon & Cheques", Icons.Filled.AccountBalance, onOpenCashBank))
      }
      if (staffRole.canRecordPaymentsAndExpenses) {
        add(ToolEntry(strings.expenses, "Categorized expenses with GST ITC & account link", Icons.Filled.Receipt, onOpenExpenses))
      }
      add(ToolEntry(strings.godowns, "Multi-warehouse stock & movement timeline", Icons.Filled.Warehouse, onOpenGodowns))
      if (staffRole.canCreateOrEditVouchers) {
        add(ToolEntry(strings.recurringBillsLabel, "Automated Daily, Weekly & Monthly bill schedules", Icons.Filled.EventRepeat, onOpenRecurring))
        add(ToolEntry(strings.voiceBill, "Speak party, items & rates hands-free", Icons.Filled.Mic, onOpenVoiceBill))
        add(ToolEntry(strings.scanBill, "Extract GSTIN, bill # & items from photo", Icons.Filled.DocumentScanner, onOpenOcrScan))
      }
      add(ToolEntry("Bulk Payment Reminders", "Send WhatsApp & UPI collection reminders fast", Icons.Filled.Campaign, onOpenBulkReminders))
      add(ToolEntry(strings.businessCardLabel, "Digital visiting card & festival greetings with UPI QR", Icons.Filled.Badge, onOpenBusinessCard))
      add(ToolEntry(strings.productCatalogueLabel, "Generate & share item price catalogue PDF", Icons.AutoMirrored.Filled.MenuBook, onShareCataloguePdf))
      if (staffRole.canManageStaff) {
        add(ToolEntry("${strings.staffAndRolesLabel} ($staffRoleLabel)", "Multi-user PIN roles & tamper-evident audit log", Icons.Filled.Groups, onOpenStaffAndAudit))
        add(ToolEntry("Staff Attendance & Payroll", "Daily attendance register, overtime, advances & payslip PDF", Icons.Filled.Badge, onOpenStaffAttendance))
      }
      add(ToolEntry("Loyalty & Rewards", "Customer reward points pool & top customer leaderboard", Icons.Filled.CardGiftcard, onOpenLoyalty))
      add(ToolEntry("GST Rate & HSN Finder", "Searchable HSN/SAC codes & GST slab directory", Icons.Filled.Percent, onOpenGstFinder))
      if (staffRole.canManageBusinessSettings) {
        add(ToolEntry("Invoice Settings & Preview", "Live invoice theme preview, prefixes, columns & T&C", Icons.Filled.Tune, onOpenInvoiceSettings))
      }
      add(ToolEntry(strings.calculator, "Quick billing & +GST / -GST calculator", Icons.Filled.Calculate, onOpenCalculator))
      if (staffRole.canDeleteOrReset) {
        add(ToolEntry("${strings.recycleBin} ($deletedCount)", "Recover or purge deleted bills & vouchers", Icons.Filled.RestoreFromTrash, onOpenRecycleBin))
      }
      add(ToolEntry(strings.helpAndFaqLabel, "GST filing checklist, offline CSV guide & thermal print help", Icons.AutoMirrored.Filled.HelpOutline, onOpenHelp))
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
            "For You ✨",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Text(
            "GST billing, payroll, loyalty, reports, and smart business tools",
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
fun SmartCalculatorScreen(
  onBack: () -> Unit,
  soundEnabled: Boolean = true,
  strings: AppStrings = AppLocalization.forLang("en"),
  onToggleSound: ((Boolean) -> Unit)? = null,
) {
  val view = LocalView.current
  val haptic = LocalHapticFeedback.current
  var display by remember { mutableStateOf("0") }
  var pendingOp by remember { mutableStateOf<String?>(null) }
  var operand by remember { mutableStateOf<Double?>(null) }
  var resetNext by remember { mutableStateOf(false) }
  var calcSound by remember(soundEnabled) { mutableStateOf(soundEnabled) }
  var decimalPlaces by remember { mutableIntStateOf(2) }

  fun playClickFeedback() {
    if (calcSound) {
      runCatching { view.playSoundEffect(SoundEffectConstants.CLICK) }
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  fun currentNum(): Double = display.toDoubleOrNull() ?: 0.0
  fun formatNum(v: Double): String {
    val l = v.toLong()
    return if (v == l.toDouble()) l.toString()
    else String.format(Locale.ENGLISH, "%.${decimalPlaces}f", v).trimEnd('0').trimEnd('.')
  }

  fun pressDigit(d: String) {
    if (resetNext || display == "0") {
      display = if (d == ".") "0." else d
      resetNext = false
    } else if (d != "." || !display.contains(".")) {
      display += d
    }
  }

  fun pressOp(op: String) {
    val cur = currentNum()
    if (operand != null && pendingOp != null && !resetNext) {
      val res =
        when (pendingOp) {
          "+" -> operand!! + cur
          "-" -> operand!! - cur
          "×" -> operand!! * cur
          "÷" -> if (cur != 0.0) operand!! / cur else 0.0
          else -> cur
        }
      operand = res
      display = formatNum(res)
    } else {
      operand = cur
    }
    pendingOp = op
    resetNext = true
  }

  fun applyGst(pct: Double, add: Boolean) {
    playClickFeedback()
    val cur = currentNum()
    val res = if (add) cur * (1.0 + pct / 100.0) else cur / (1.0 + pct / 100.0)
    display = formatNum(res)
    resetNext = true
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.calculator) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.End) {
          Text(
            text = if (operand != null && pendingOp != null) "${formatNum(operand!!)} $pendingOp" else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(display, style = TabularMoneyLarge, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
        }
      }

      Row(
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = calcSound,
          onClick = {
            calcSound = !calcSound
            onToggleSound?.invoke(calcSound)
          },
          label = { Text(if (calcSound) "Click Sound: On" else "Click Sound: Off") },
        )
        listOf(2, 3, 4).forEach { dec ->
          FilterChip(
            selected = decimalPlaces == dec,
            onClick = { decimalPlaces = dec },
            label = { Text("${dec} dec") },
          )
        }
      }

      Row(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(5, 12, 18, 28).forEach { pct ->
          OutlinedButton(onClick = { applyGst(pct.toDouble(), add = true) }, modifier = Modifier.weight(1f)) {
            Text("+${pct}%", maxLines = 1)
          }
        }
      }
      Row(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(5, 12, 18, 28).forEach { pct ->
          OutlinedButton(onClick = { applyGst(pct.toDouble(), add = false) }, modifier = Modifier.weight(1f)) {
            Text("-${pct}%", maxLines = 1)
          }
        }
      }

      val rows =
        listOf(
          listOf("C", "⌫", "%", "÷"),
          listOf("7", "8", "9", "×"),
          listOf("4", "5", "6", "-"),
          listOf("1", "2", "3", "+"),
          listOf("00", "0", ".", "="),
        )
      rows.forEach { r ->
        Row(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          r.forEach { key ->
            val isAction = key in listOf("C", "⌫", "%", "÷", "×", "-", "+", "=")
            Button(
              onClick = {
                playClickFeedback()
                when (key) {
                  "C" -> { display = "0"; operand = null; pendingOp = null }
                  "⌫" -> display = if (display.length > 1) display.dropLast(1) else "0"
                  "%" -> display = formatNum(currentNum() / 100.0)
                  "÷", "×", "-", "+" -> pressOp(key)
                  "=" -> { pressOp("="); pendingOp = null }
                  else -> pressDigit(key)
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(54.dp),
            ) {
              Text(key, style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (isAction) FontWeight.Bold else FontWeight.Medium))
            }
          }
        }
      }
    }
  }
}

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
) {
  var selectedTheme by remember { mutableStateOf(currentThemeId) }
  var selectedColor by remember { mutableStateOf(currentColorHex) }
  val colors = listOf("#1E3A5F", "#0F766E", "#7C2D12", "#4338CA", "#9D174D", "#111827")

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Invoice Theme & Accent Color", style = MaterialTheme.typography.titleLarge)
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEach { hex ->
          val c = Color(android.graphics.Color.parseColor(hex))
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(36.dp)
                .clip(CircleShape)
                .background(c)
                .clickable { selectedColor = hex }
                .padding(2.dp),
            contentAlignment = Alignment.Center,
          ) {
            if (selectedColor == hex) {
              Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color.White))
            }
          }
        }
      }
      LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(InvoiceTheme.entries) { theme ->
          Card(
            colors = CardDefaults.cardColors(
              containerColor = if (selectedTheme == theme.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().clickable { selectedTheme = theme.id },
          ) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(theme.displayName, style = MaterialTheme.typography.titleSmall)
              Text(
                when {
                  theme.isThermal -> "80mm Roll"
                  theme.isA5 -> "A5 Compact"
                  else -> "A4"
                },
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
        }
      }
      Button(onClick = { onSelect(selectedTheme, selectedColor) }, modifier = Modifier.fillMaxWidth()) {
        Text("Apply Theme")
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}
