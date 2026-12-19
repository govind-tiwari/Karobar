package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.PartyEntity
import com.example.domain.GstCalculator
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.DailySalePoint
import com.example.ui.DashboardMetrics
import com.example.ui.SyncUiState
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.InvoiceStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
  activeBusiness: BusinessEntity,
  businesses: List<BusinessEntity>,
  metrics: DashboardMetrics,
  recentInvoices: List<InvoiceWithLines>,
  syncState: SyncUiState,
  onSelectBusiness: (String) -> Unit,
  onAddNewBusiness: () -> Unit,
  onSyncNow: () -> Unit,
  onCreateInvoice: () -> Unit,
  onQuickAddParty: () -> Unit,
  onQuickAddItem: () -> Unit,
  onQuickRecordPayment: () -> Unit,
  onOpenInvoice: (String) -> Unit,
  onOpenLowStockItems: () -> Unit,
  contentPadding: PaddingValues,
  onOpenCashBank: () -> Unit = {},
  onOpenExpenses: () -> Unit = {},
  onOpenReports: () -> Unit = {},
  onOpenVoiceBill: () -> Unit = {},
  onOpenOcrScan: () -> Unit = {},
  onOpenPosCounter: () -> Unit = {},
  onOpenRecurring: () -> Unit = {},
  onOpenBusinessCard: () -> Unit = {},
  onShareCataloguePdf: () -> Unit = {},
  onQuickPayInvoice: ((InvoiceWithLines) -> Unit)? = null,
  partiesById: Map<String, PartyEntity> = emptyMap(),
  onOpenPartiesFiltered: (String) -> Unit = { onOpenCashBank() },
  onOpenInvoices: () -> Unit = {},
  strings: AppStrings = AppLocalization.forLang("en"),
  onOpenCaExport: () -> Unit = {},
  canViewFinancials: Boolean = true,
  dueChequesTodayCount: Int = 0,
  dueRemindersCount: Int = 0,
  onMarkReminded: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.ENGLISH) }
  var switcherExpanded by remember { mutableStateOf(false) }
  var metricsExpanded by remember { mutableStateOf(false) }
  var quickActionsExpanded by remember { mutableStateOf(true) }
  var showAlertsDialog by remember { mutableStateOf(false) }
  var showQuickTour by remember { mutableStateOf(false) }
  var tourStep by remember { mutableIntStateOf(0) }

  val nowMs = remember(recentInvoices) { System.currentTimeMillis() }
  val overdueCount =
    remember(recentInvoices, nowMs) {
      recentInvoices.count { iw ->
        val inv = iw.invoice
        inv.status != "CANCELLED" &&
          inv.paidPaise < inv.grandTotalPaise &&
          inv.dueDateMs != null &&
          inv.dueDateMs < nowMs
      }
    }

  PullToRefreshBox(
    isRefreshing = syncState is SyncUiState.Syncing,
    onRefresh = onSyncNow,
    modifier = Modifier.fillMaxSize(),
  ) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
  val isWideScreen = maxWidth >= 600.dp
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding() + 12.dp,
        bottom = contentPadding.calculateBottomPadding() + 92.dp,
        start = 16.dp,
        end = 16.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Top Header Row
    item {
      Row(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box {
          Surface(
            onClick = { switcherExpanded = true },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.testTag("business_switcher_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Icon(
                Icons.Filled.Storefront,
                contentDescription = "Switch business",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Column {
                Text(
                  text = activeBusiness.legalName,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (activeBusiness.gstin.isNotBlank()) "GSTIN: ${activeBusiness.gstin}"
                    else "${activeBusiness.stateName} (${activeBusiness.stateCode})",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          DropdownMenu(
            expanded = switcherExpanded,
            onDismissRequest = { switcherExpanded = false },
          ) {
            businesses.forEach { biz ->
              DropdownMenuItem(
                text = { Text(biz.legalName) },
                onClick = {
                  onSelectBusiness(biz.id)
                  switcherExpanded = false
                },
              )
            }
            DropdownMenuItem(
              text = { Text("+ Add Another Business") },
              onClick = {
                switcherExpanded = false
                onAddNewBusiness()
              },
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          IconButton(
            onClick = {
              tourStep = 0
              showQuickTour = true
            },
            modifier = Modifier.testTag("dashboard_quick_tour_btn"),
          ) {
            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = strings.quickTourLabel)
          }
          val totalAlerts = overdueCount + metrics.lowStockCount + dueChequesTodayCount + dueRemindersCount
          IconButton(
            onClick = { showAlertsDialog = true },
            modifier = Modifier.testTag("dashboard_alerts_bell_btn"),
          ) {
            if (totalAlerts > 0) {
              BadgedBox(badge = { Badge { Text(totalAlerts.toString()) } }) {
                Icon(Icons.Filled.Notifications, contentDescription = "Alerts ($totalAlerts)")
              }
            } else {
              Icon(Icons.Filled.Notifications, contentDescription = "Alerts")
            }
          }
          SyncStatusBadge(
            syncState = syncState,
            pendingCount = metrics.pendingSyncCount,
            onClick = onSyncNow,
          )
        }
      }
    }

    // Receivables / Payables Split Cards
    item {
      Row(
        modifier = Modifier.widthIn(max = if (isWideScreen) 1080.dp else 720.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        PolarityMetricCard(
          label = strings.toCollect,
          amount = GstCalculator.formatInr(metrics.toCollectPaise),
          icon = Icons.Filled.ArrowDownward,
          accentColor = ledgerColors.collect,
          containerColor = ledgerColors.collectContainer,
          onContainerColor = ledgerColors.onCollectContainer,
          modifier = Modifier.weight(1f).clickable { onOpenPartiesFiltered("COLLECT") }.testTag("dash_collect_card"),
        )
        PolarityMetricCard(
          label = strings.toPay,
          amount = GstCalculator.formatInr(metrics.toPayPaise),
          icon = Icons.Filled.ArrowUpward,
          accentColor = ledgerColors.pay,
          containerColor = ledgerColors.payContainer,
          onContainerColor = ledgerColors.onPayContainer,
          modifier = Modifier.weight(1f).clickable { onOpenPartiesFiltered("PAY") }.testTag("dash_pay_card"),
        )
        if (isWideScreen && canViewFinancials) {
          PolarityMetricCard(
            label = strings.cashAndBank,
            amount = GstCalculator.formatInr(metrics.cashAndBankPaise),
            icon = Icons.Filled.AccountBalanceWallet,
            accentColor = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            onContainerColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f).clickable { onOpenCashBank() },
          )
          PolarityMetricCard(
            label = strings.expenses,
            amount = GstCalculator.formatInr(metrics.monthExpensesPaise),
            icon = Icons.Filled.Receipt,
            accentColor = MaterialTheme.colorScheme.tertiary,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            onContainerColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.weight(1f).clickable { onOpenExpenses() },
          )
        }
      }
    }

    // Monthly Sales & Expandable Metrics + 7-Day Bar Chart
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ledgerColors.cardBorder),
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Column {
              Text(
                strings.monthSales,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = GstCalculator.formatInr(metrics.monthSalesPaise),
                style = TabularMoneyLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Surface(
                color = ledgerColors.gstContainer,
                shape = RoundedCornerShape(10.dp),
              ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                  Text(
                    "GST Output",
                    style = MaterialTheme.typography.labelSmall,
                    color = ledgerColors.onGstContainer,
                  )
                  Text(
                    GstCalculator.formatInr(metrics.monthGstPaise),
                    style = TabularMoneyMedium,
                    color = ledgerColors.onGstContainer,
                  )
                }
              }
              IconButton(
                onClick = { metricsExpanded = !metricsExpanded },
                modifier = Modifier.testTag("toggle_more_metrics_btn"),
              ) {
                Icon(
                  if (metricsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                  contentDescription = if (metricsExpanded) "Hide extra metrics" else "Show more metrics",
                )
              }
            }
          }

          if (metricsExpanded && canViewFinancials) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Text(strings.monthPurchases, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                  Text(GstCalculator.formatInr(metrics.monthPurchasesPaise), style = TabularMoneyMedium, maxLines = 1)
                }
              }
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Text(strings.monthExpenses, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                  Text(GstCalculator.formatInr(metrics.monthExpensesPaise), style = TabularMoneyMedium, maxLines = 1)
                }
              }
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Text(strings.netGstLiability, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                  Text(GstCalculator.formatInr(metrics.monthGstPaise), style = TabularMoneyMedium, maxLines = 1)
                }
              }
            }
          }

          SevenDaySalesChart(
            points = metrics.last7DaysSales,
            barColor = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
          )
        }
      }
    }

    // Overdue Alert Banner if any
    if (overdueCount > 0) {
      item {
        Surface(
          color = ledgerColors.payContainer,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("overdue_alert_banner"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              Icons.Filled.Schedule,
              contentDescription = strings.overdueBillsLabel,
              tint = ledgerColors.onPayContainer,
            )
            Text(
              text = "$overdueCount ${strings.overdueBillsLabel.lowercase()} invoice(s) past due date",
              style = MaterialTheme.typography.titleSmall,
              color = ledgerColors.onPayContainer,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenReports) {
              Text("Ageing")
            }
          }
        }
      }
    }

    // Low Stock Alert Banner if any
    if (metrics.lowStockCount > 0) {
      item {
        Surface(
          onClick = onOpenLowStockItems,
          color = ledgerColors.gstContainer,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              Icons.Filled.WarningAmber,
              contentDescription = "Low stock alert",
              tint = ledgerColors.onGstContainer,
            )
            Text(
              text = "${metrics.lowStockCount} item(s) at or below low-stock threshold",
              style = MaterialTheme.typography.titleSmall,
              color = ledgerColors.onGstContainer,
            )
          }
        }
      }
    }

    // Quick Actions Rows
    item {
      Column(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.clickable { quickActionsExpanded = !quickActionsExpanded }.testTag("five_cta_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(strings.quickActions, style = MaterialTheme.typography.titleMedium)
            Icon(
              if (quickActionsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
              contentDescription = "Toggle Quick Actions",
              modifier = Modifier.size(18.dp),
            )
          }
          TextButton(
            onClick = onOpenCaExport,
            modifier = Modifier.testTag("dashboard_ca_export_btn"),
          ) {
            Text("CA Export")
          }
        }
        if (quickActionsExpanded) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QuickActionTile(
            label = strings.createBill,
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            onClick = onCreateInvoice,
            modifier = Modifier.weight(1f).testTag("quick_new_bill"),
          )
          QuickActionTile(
            label = "Payment In",
            icon = Icons.Filled.Payments,
            onClick = onQuickRecordPayment,
            modifier = Modifier.weight(1f).testTag("quick_payment_in"),
          )
          QuickActionTile(
            label = strings.addParty,
            icon = Icons.Filled.PersonAdd,
            onClick = onQuickAddParty,
            modifier = Modifier.weight(1f).testTag("quick_add_party"),
          )
          QuickActionTile(
            label = strings.addItem,
            icon = Icons.Filled.Inventory2,
            onClick = onQuickAddItem,
            modifier = Modifier.weight(1f).testTag("quick_add_item"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QuickActionTile(
            label = strings.posCounterLabel,
            icon = Icons.Filled.PointOfSale,
            onClick = onOpenPosCounter,
            modifier = Modifier.weight(1f).testTag("quick_pos_counter"),
          )
          QuickActionTile(
            label = strings.voiceBill,
            icon = Icons.Filled.Mic,
            onClick = onOpenVoiceBill,
            modifier = Modifier.weight(1f),
          )
          QuickActionTile(
            label = strings.scanBill,
            icon = Icons.Filled.DocumentScanner,
            onClick = onOpenOcrScan,
            modifier = Modifier.weight(1f),
          )
          QuickActionTile(
            label = strings.reports,
            icon = Icons.Filled.Assessment,
            onClick = onOpenReports,
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QuickActionTile(
            label = strings.recurringBillsLabel,
            icon = Icons.Filled.Repeat,
            onClick = onOpenRecurring,
            modifier = Modifier.weight(1f).testTag("quick_recurring_bills"),
          )
          QuickActionTile(
            label = strings.businessCardLabel,
            icon = Icons.Filled.ContactPage,
            onClick = onOpenBusinessCard,
            modifier = Modifier.weight(1f).testTag("quick_business_card"),
          )
          QuickActionTile(
            label = strings.productCatalogueLabel,
            icon = Icons.AutoMirrored.Filled.MenuBook,
            onClick = onShareCataloguePdf,
            modifier = Modifier.weight(1f).testTag("quick_catalogue_pdf"),
          )
          QuickActionTile(
            label = strings.expenses,
            icon = Icons.Filled.Receipt,
            onClick = onOpenExpenses,
            modifier = Modifier.weight(1f),
          )
        }
        }
      }
    }

    // Cash & Bank + Month Expenses quick KPI row (shown separately on compact phones; folded into 4-up KPI row on >= 600dp)
    if (!isWideScreen && canViewFinancials) {
      item {
        Row(
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            onClick = onOpenCashBank,
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column {
                Text(strings.cashAndBank, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(GstCalculator.formatInr(metrics.cashAndBankPaise), style = TabularMoneyMedium, maxLines = 1)
              }
            }
          }
          Surface(
            onClick = onOpenExpenses,
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Filled.Receipt, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
              Column {
                Text(strings.expenses, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(GstCalculator.formatInr(metrics.monthExpensesPaise), style = TabularMoneyMedium, maxLines = 1)
              }
            }
          }
        }
      }
    }

    // Recent Bills
    item {
      Row(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Recent Bills", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onOpenInvoices, modifier = Modifier.testTag("view_all_invoices_btn")) {
          Text("View All (${recentInvoices.size}) >")
        }
      }
    }

    if (recentInvoices.isEmpty()) {
      item {
        EmptyLedgerCard(
          title = "Ready for your first GST bill",
          subtitle = "Add a party and items, or jump straight into creating an invoice.",
          actionLabel = "Create First Invoice",
          onAction = onCreateInvoice,
          modifier = Modifier.widthIn(max = 720.dp),
        )
      }
    } else {
      items(recentInvoices, key = { it.invoice.id }) { item ->
        val inv = item.invoice
        val duePaise = (inv.grandTotalPaise - inv.paidPaise).coerceAtLeast(0L)
        val isOverdue = inv.status != "CANCELLED" && duePaise > 0L && inv.dueDateMs != null && inv.dueDateMs < nowMs
        val invParty = partiesById[inv.partyId]

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, ledgerColors.cardBorder),
          modifier =
            Modifier.widthIn(max = 720.dp)
              .fillMaxWidth()
              .clickable { onOpenInvoice(inv.id) }
              .testTag("dashboard_invoice_${inv.invoiceNumber}"),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(inv.partyName, style = MaterialTheme.typography.titleMedium)
                  if (isOverdue) {
                    StatusPill(
                      text = strings.overdueBillsLabel,
                      containerColor = ledgerColors.payContainer,
                      contentColor = ledgerColors.onPayContainer,
                    )
                  }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  "${inv.invoiceNumber} • ${dateFmt.format(Date(inv.invoiceDateMs))}",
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

            // Inline Quick Actions (Pay / WhatsApp / PDF)
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
              horizontalArrangement = Arrangement.End,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (duePaise > 0L && inv.status != "CANCELLED" && onQuickPayInvoice != null) {
                IconButton(
                  onClick = { onQuickPayInvoice(item) },
                  modifier = Modifier.testTag("dash_pay_${inv.invoiceNumber}"),
                ) {
                  Icon(Icons.Filled.Payments, contentDescription = "Receive Payment", tint = ledgerColors.collect)
                }
              }
              if (duePaise > 0L && invParty != null && inv.status != "CANCELLED") {
                IconButton(
                  onClick = {
                    InvoicePdfGenerator.sharePaymentReminder(context, activeBusiness, invParty, duePaise)
                    onMarkReminded(invParty.id)
                  },
                  modifier = Modifier.testTag("dash_remind_${inv.invoiceNumber}"),
                ) {
                  Icon(Icons.Filled.Share, contentDescription = "WhatsApp Reminder", tint = MaterialTheme.colorScheme.primary)
                }
              }
              IconButton(
                onClick = {
                  InvoicePdfGenerator.generateAndShareInvoice(context, activeBusiness, invParty, item)
                },
                modifier = Modifier.testTag("dash_pdf_${inv.invoiceNumber}"),
              ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = "Share Bill PDF", tint = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }
  }
  }
  }

  if (showAlertsDialog) {
    val totalAlerts = overdueCount + metrics.lowStockCount + dueChequesTodayCount + dueRemindersCount
    AlertDialog(
      onDismissRequest = { showAlertsDialog = false },
      title = { Text(strings.alertsInboxTitle) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (totalAlerts == 0) {
            Text("All caught up — zero overdue bills, due cheques, reminders, or low-stock alerts.", style = MaterialTheme.typography.bodyMedium)
          } else {
            if (overdueCount > 0) {
              Text("• $overdueCount bill(s) past due date", style = MaterialTheme.typography.bodyMedium, color = ledgerColors.pay)
              TextButton(onClick = { showAlertsDialog = false; onOpenReports() }) {
                Text("Open Party Ageing ->")
              }
            }
            if (metrics.lowStockCount > 0) {
              Text("• ${metrics.lowStockCount} item(s) at or below low-stock alert", style = MaterialTheme.typography.bodyMedium, color = ledgerColors.gstBadge)
              TextButton(onClick = { showAlertsDialog = false; onOpenLowStockItems() }) {
                Text("View Low Stock Items ->")
              }
            }
            if (dueChequesTodayCount > 0) {
              Text("• $dueChequesTodayCount pending cheque(s) due today or earlier", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
              TextButton(onClick = { showAlertsDialog = false; onOpenCashBank() }) {
                Text("Open Cheque Tracker ->")
              }
            }
            if (dueRemindersCount > 0) {
              Text("• $dueRemindersCount party follow-up reminder(s) due", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
              TextButton(onClick = { showAlertsDialog = false; onOpenPartiesFiltered("ALL") }) {
                Text("Open Party Follow-ups ->")
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showAlertsDialog = false }) { Text("Close") }
      },
    )
  }

  if (showQuickTour) {
    val tourSlides = listOf(
      "1/4 • Fast GST Billing & POS Counter" to "Tap 'Create Bill' for Tax Invoices, Quotations, Challans & Credit Notes, or open POS Counter for 1-tap retail checkout with Cash Change calculation.",
      "2/4 • Party Khata, UPI QR & Reminders" to "Track receivables & payables per customer/supplier, send WhatsApp UPI reminders, log PDC cheques, and schedule payment follow-ups.",
      "3/4 • Inventory, Godowns & Sticker Sheets" to "Manage batches, expiry dates, IMEI/serial numbers, multiple godowns, and print A4 3×7 or 4×8 barcode sticker label sheets.",
      "4/4 • Reports, GSTR-1/2B/3B & Offline ZIP" to "Export CA Packs, GSTR-1 JSON, check GSTR-2B CSV matches offline, and keep 100% control over local backups with zero paid dependencies.",
    )
    val (slideTitle, slideBody) = tourSlides[tourStep.coerceIn(0, tourSlides.lastIndex)]
    AlertDialog(
      onDismissRequest = { showQuickTour = false },
      title = { Text(slideTitle) },
      text = { Text(slideBody, style = MaterialTheme.typography.bodyMedium) },
      confirmButton = {
        Button(
          onClick = {
            if (tourStep < tourSlides.lastIndex) tourStep += 1 else showQuickTour = false
          },
          modifier = Modifier.testTag("quick_tour_next_btn"),
        ) { Text(if (tourStep < tourSlides.lastIndex) "Next" else "Finish") }
      },
      dismissButton = {
        TextButton(onClick = { showQuickTour = false }) { Text("Skip") }
      },
    )
  }
}

@Composable
private fun PolarityMetricCard(
  label: String,
  amount: String,
  icon: ImageVector,
  accentColor: Color,
  containerColor: Color,
  onContainerColor: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          color = containerColor,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.size(28.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = onContainerColor,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = amount,
        style = TabularMoneyLarge.copy(fontWeight = FontWeight.Bold),
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SevenDaySalesChart(
  points: List<DailySalePoint>,
  barColor: Color,
  trackColor: Color,
) {
  val maxVal = (points.maxOfOrNull { it.totalPaise } ?: 0L).coerceAtLeast(1L)
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
      if (points.isEmpty()) return@Canvas
      val count = points.size
      val slotWidth = size.width / count
      val barWidth = (slotWidth * 0.48f).coerceAtMost(36.dp.toPx())
      points.forEachIndexed { idx, pt ->
        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
        drawRoundRect(
          color = trackColor,
          topLeft = Offset(left, 0f),
          size = Size(barWidth, size.height),
          cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        val ratio = pt.totalPaise.toFloat() / maxVal.toFloat()
        val barH = (size.height * ratio).coerceAtLeast(if (pt.totalPaise > 0L) 6.dp.toPx() else 0f)
        if (barH > 0f) {
          drawRoundRect(
            color = barColor,
            topLeft = Offset(left, size.height - barH),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
          )
        }
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceAround,
    ) {
      points.forEach { pt ->
        Text(
          text = pt.dayLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun QuickActionTile(
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.heightIn(min = 74.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
