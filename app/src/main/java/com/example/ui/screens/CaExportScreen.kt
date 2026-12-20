package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.domain.ReportsAndComplianceEngine
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.PartyWithBalance
import com.example.ui.components.ActionTileRow
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSectionCard

/**
 * Guided Accountant / CA Report Bundle Export screen (`navigation_ca_export` parity).
 * Builds a single local ZIP archive (GSTR-1 JSON, Tally XML, Excel, CSVs) at zero cost.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaExportScreen(
  business: BusinessEntity,
  parties: List<PartyWithBalance>,
  items: List<ItemEntity>,
  invoices: List<InvoiceWithLines>,
  expenses: List<ExpenseEntity>,
  bankAccounts: List<BankAccountEntity>,
  onShowMessage: (String) -> Unit,
  onBack: () -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((com.example.domain.GatedFeature) -> Unit)? = null,
) {
  val context = LocalContext.current
  var caName by remember { mutableStateOf("") }
  var caEmail by remember { mutableStateOf("") }
  var preset by remember { mutableStateOf(ReportDateRangePreset.THIS_MONTH) }
  var includeGstr1 by remember { mutableStateOf(true) }
  var includeGstr3b by remember { mutableStateOf(true) }
  var includeExcel by remember { mutableStateOf(true) }
  var includeTally by remember { mutableStateOf(true) }
  var includeCsvs by remember { mutableStateOf(true) }
  var exportedMsg by remember { mutableStateOf<String?>(null) }
  val hasAnyFormat = includeGstr1 || includeGstr3b || includeExcel || includeTally || includeCsvs

  val (startMs, endMs) = remember(preset) { resolveReportDateBounds(preset, null, null) }
  val filteredVouchers = remember(invoices, startMs, endMs) {
    invoices.filter { iw ->
      val dt = iw.invoice.invoiceDateMs
      (startMs == null || dt >= startMs) && (endMs == null || dt <= endMs)
    }
  }
  val filteredExpenses = remember(expenses, startMs, endMs) {
    expenses.filter { e ->
      val dt = e.expenseDateMs
      (startMs == null || dt >= startMs) && (endMs == null || dt <= endMs)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.caExportTitle) },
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
        Column(
          modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          HorizontalDivider()
          if (!hasAnyFormat) {
            Text(
              "Select at least one export format above to generate a CA pack.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.testTag("ca_export_validation_error"),
            )
          }
          exportedMsg?.let { msg ->
            Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
          }
          Button(
            enabled = hasAnyFormat,
            onClick = {
              if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.CA_EXPORT_PACK, entitlement)) {
                onRequestUpgrade?.invoke(com.example.domain.GatedFeature.CA_EXPORT_PACK)
                return@Button
              }
              val zipBytes = ReportsAndComplianceEngine.buildCaBundleZip(
                business = business,
                periodLabel = preset.name,
                caName = caName,
                caEmail = caEmail,
                vouchers = filteredVouchers,
                expenses = filteredExpenses,
                parties = parties.map { it.party },
                items = items,
                bankAccounts = bankAccounts,
                partyBalances = parties.map { it.balancePaise },
                includeGstr1 = includeGstr1,
                includeExcel = includeExcel,
                includeTallyXml = includeTally,
                includeCsvs = includeCsvs,
                includeGstr3b = includeGstr3b,
              )
              InvoicePdfGenerator.shareBinaryExportFile(
                context = context,
                fileName = "Karobar_CA_Pack_${preset.name}.zip",
                mimeType = "application/zip",
                bytes = zipBytes,
                chooserTitle = "Share CA Compliance Pack (.zip)",
              ).fold(
                onSuccess = { exportedMsg = "Prepared Karobar_CA_Pack_${preset.name}.zip (${zipBytes.size / 1024} KB)" },
                onFailure = { onShowMessage("CA Export failed: ${it.message}") },
              )
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("ca_export_share_btn"),
          ) {
            Icon(Icons.Filled.Archive, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.generateZipLabel)
          }
        }
      }
    },
  ) { innerPadding ->
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
          top = innerPadding.calculateTopPadding() + 10.dp,
          bottom = innerPadding.calculateBottomPadding() + 16.dp,
          start = 16.dp,
          end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
      ) {
      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.accountantDetailsPeriodTitle, style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
              value = caName,
              onValueChange = { caName = it },
              label = { Text("CA / Accountant Name (Optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("ca_name_input"),
            )
            OutlinedTextField(
              value = caEmail,
              onValueChange = { caEmail = it },
              label = { Text("CA Email / Phone (For Reference)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(
                ReportDateRangePreset.THIS_MONTH to strings.dateFilterThisMonth,
                ReportDateRangePreset.LAST_MONTH to strings.dateFilterLastMonth,
                ReportDateRangePreset.THIS_QUARTER to strings.dateFilterQuarter,
                ReportDateRangePreset.THIS_FY to "This FY",
                ReportDateRangePreset.ALL to strings.dateFilterAll,
              ).forEach { (p, label) ->
                FlobizFilterChip(selected = preset == p, onClick = { preset = p }, label = label)
              }
            }
            Text(
              "Included in period: ${filteredVouchers.size} ${if (filteredVouchers.size == 1) "voucher" else "vouchers"}, ${filteredExpenses.size} ${if (filteredExpenses.size == 1) "expense" else "expenses"}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          ActionTileRow(
            icon = Icons.Filled.Description,
            title = strings.gstr1JsonTitle,
            subtitle = strings.gstr1JsonSubtitle,
            checked = includeGstr1,
            onCheckedChange = { includeGstr1 = it },
            showDivider = true,
          )
          ActionTileRow(
            icon = Icons.Filled.Description,
            title = strings.gstr3bJsonTitle,
            subtitle = strings.gstr3bJsonSubtitle,
            checked = includeGstr3b,
            onCheckedChange = { includeGstr3b = it },
            showDivider = true,
          )
          ActionTileRow(
            icon = Icons.Filled.TableChart,
            title = strings.excelReportsTitle,
            subtitle = strings.excelReportsSubtitle,
            checked = includeExcel,
            onCheckedChange = { includeExcel = it },
            showDivider = true,
          )
          ActionTileRow(
            icon = Icons.Filled.Description,
            title = strings.tallyXmlTitle,
            subtitle = strings.tallyXmlSubtitle,
            checked = includeTally,
            onCheckedChange = { includeTally = it },
            showDivider = true,
          )
          ActionTileRow(
            icon = Icons.Filled.TableChart,
            title = strings.rawCsvTitle,
            subtitle = strings.rawCsvSubtitle,
            checked = includeCsvs,
            onCheckedChange = { includeCsvs = it },
          )
        }
      }
    }
  }
}
