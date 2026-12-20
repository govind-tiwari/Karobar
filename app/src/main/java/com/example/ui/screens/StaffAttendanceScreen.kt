package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StaffSalaryPaymentEntity
import com.example.domain.GstCalculator
import com.example.domain.ReportsAndComplianceEngine
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FlobizFilterChip
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.PartyAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Offline Staff Attendance & Payroll Management screen reproducing myBillBook's `sam` module:
 * Daily P/HD/PL/WO/A register, overtime entry, monthly auto-payroll, advances & payslip PDF export.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffAttendanceScreen(
  business: BusinessEntity?,
  staffMembers: List<StaffMemberEntity>,
  attendanceList: List<StaffAttendanceEntity>,
  salaryPayments: List<StaffSalaryPaymentEntity>,
  bankAccounts: List<BankAccountEntity>,
  onMarkAttendance: (StaffMemberEntity, String, String, Int, Long, String) -> Unit,
  onMarkAllPresent: (String) -> Unit,
  onRecordSalaryEntry: (StaffMemberEntity, String, String, Long, String, String, String) -> Unit,
  onUpdateStaffRate: (StaffMemberEntity, Long, String) -> Unit,
  onOpenStaffManager: () -> Unit,
  onShowMessage: (String) -> Unit,
  onBack: () -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH) }
  val displayFmt = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH) }

  var selectedTab by remember { mutableIntStateOf(0) }
  var dayOffset by remember { mutableIntStateOf(0) }

  val selectedCal = remember(dayOffset) {
    Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dayOffset) }
  }
  val dateKey = remember(selectedCal) { dayFmt.format(selectedCal.time) }
  val monthKey = remember(dateKey) { dateKey.take(7) }

  val activeStaff = remember(staffMembers) { staffMembers.filter { !it.deleted && it.active } }
  val payrollRows = remember(activeStaff, attendanceList, salaryPayments, monthKey) {
    ReportsAndComplianceEngine.computeStaffPayrollForMonth(activeStaff, attendanceList, salaryPayments, monthKey)
  }

  var overtimeTarget by remember { mutableStateOf<StaffMemberEntity?>(null) }
  var salaryTarget by remember { mutableStateOf<Pair<StaffMemberEntity, String>?>(null) }
  var rateTarget by remember { mutableStateOf<StaffMemberEntity?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.staffAttendanceTitle) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) }
        },
        actions = {
          TextButton(onClick = onOpenStaffManager) { Text(strings.staffBtnLabel) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(top = innerPadding.calculateTopPadding()),
    ) {
      PrimaryTabRow(selectedTabIndex = selectedTab) {
        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.attendanceTabLabel) })
        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("${strings.payrollTabLabel} ($monthKey)") })
        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.ledgerRatesTabLabel) })
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, innerPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (activeStaff.isEmpty()) {
          item {
            EmptyLedgerCard(
              title = strings.noActiveStaffTitle,
              subtitle = strings.staffAttendanceSubtitle,
              actionLabel = strings.addStaffMemberLabel,
              onAction = onOpenStaffManager,
            )
          }
        } else {
          when (selectedTab) {
            0 -> {
              item {
                FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    IconButton(onClick = { dayOffset-- }) {
                      Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Day")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                      Text(displayFmt.format(selectedCal.time), style = MaterialTheme.typography.titleMedium)
                      Text(dateKey, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { dayOffset++ }) {
                      Icon(Icons.Filled.ChevronRight, contentDescription = "Next Day")
                    }
                  }
                }
              }

              item {
                Row(
                  modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  val presentCount = activeStaff.count { m ->
                    attendanceList.any { !it.deleted && it.staffId == m.id && it.dateKey == dateKey && it.status in listOf("PRESENT", "WEEKLY_OFF") }
                  }
                  Text(
                    "Marked Present: $presentCount / ${activeStaff.size}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedButton(
                    onClick = { onMarkAllPresent(dateKey) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("mark_all_present_btn"),
                  ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.markAllPresentLabel)
                  }
                }
              }

              items(activeStaff, key = { it.id }) { member ->
                val mark = attendanceList.firstOrNull { !it.deleted && it.staffId == member.id && it.dateKey == dateKey }
                val currentStatus = mark?.status ?: "UNMARKED"
                FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("att_card_${member.name}")) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PartyAvatarBadge(name = member.name, size = 32.dp)
                        Column(modifier = Modifier.weight(1f)) {
                          Text(member.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                          Text(
                            "${member.role} • ${GstCalculator.formatInr(member.dailyRatePaise)}/day",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                      TextButton(onClick = { overtimeTarget = member }) {
                        Icon(Icons.Filled.AccessTime, contentDescription = null)
                        Spacer(modifier = Modifier.width(3.dp))
                        val otPay = mark?.overtimePayPaise ?: 0L
                        Text(if (otPay > 0L) "OT ${GstCalculator.formatInr(otPay)}" else "+ OT")
                      }
                    }

                    Row(
                      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      listOf(
                        "PRESENT" to "Present",
                        "HALF_DAY" to "Half Day",
                        "PAID_LEAVE" to "Paid Leave",
                        "WEEKLY_OFF" to "Weekly Off",
                        "ABSENT" to "Absent",
                      ).forEach { (code, label) ->
                        FlobizFilterChip(
                          selected = currentStatus == code,
                          onClick = {
                            onMarkAttendance(member, dateKey, code, mark?.overtimeMinutes ?: 0, mark?.overtimePayPaise ?: 0L, mark?.notes.orEmpty())
                          },
                          label = label,
                          modifier = Modifier.testTag("att_${member.name}_$code"),
                        )
                      }
                    }
                  }
                }
              }
            }

            1 -> {
              item {
                val totalPayable = payrollRows.sumOf { it.netBalanceDuePaise.coerceAtLeast(0L) }
                FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                      Text("Total Net Payable ($monthKey)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      Text(GstCalculator.formatInr(totalPayable), style = TabularMoneyLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      OutlinedButton(
                        enabled = payrollRows.isNotEmpty(),
                        onClick = {
                          val csv = buildString {
                            appendLine("Staff,Role,PresentDays,PaidLeaveDays,AbsentDays,EarnedINR,OvertimeINR,AdvDedINR,PaidINR,NetDueINR")
                            payrollRows.forEach { p ->
                              appendLine(
                                "\"${p.staffName.replace("\"", "\"\"")}\",${p.role},${p.effectivePresentDays},${p.paidLeaveDays},${p.absentDays}," +
                                  "${GstCalculator.paiseToPlainRupees(p.baseEarnedPaise)},${GstCalculator.paiseToPlainRupees(p.overtimePaise)}," +
                                  "${GstCalculator.paiseToPlainRupees(p.advancesAndDeductionsPaise)},${GstCalculator.paiseToPlainRupees(p.salaryPaidPaise)}," +
                                  GstCalculator.paiseToPlainRupees(p.netBalanceDuePaise)
                              )
                            }
                          }
                          InvoicePdfGenerator.shareExportFile(
                            context = context,
                            fileName = "staff_attendance_payroll_$monthKey.csv",
                            mimeType = "text/csv",
                            content = csv,
                            chooserTitle = "${strings.staffAttendanceTitle} CSV",
                          ).onFailure { onShowMessage("CSV export failed: ${it.message}") }
                        },
                        modifier = Modifier.weight(1f).testTag("attendance_export_csv_btn"),
                      ) { Text(strings.exportCsvLabel, maxLines = 1) }
                      if (business != null) {
                        OutlinedButton(
                          enabled = payrollRows.isNotEmpty(),
                          onClick = {
                            val rows = payrollRows.map { p ->
                              listOf(
                                p.staffName.take(18),
                                "P:${p.effectivePresentDays} PL:${p.paidLeaveDays} A:${p.absentDays}",
                                GstCalculator.formatInr(p.baseEarnedPaise + p.overtimePaise + p.bonusPaise),
                                GstCalculator.formatInr(p.salaryPaidPaise),
                                GstCalculator.formatInr(p.netBalanceDuePaise),
                              )
                            }
                            InvoicePdfGenerator.generateAndShareTabularReportPdf(
                              context = context,
                              fileName = "staff_attendance_summary_$monthKey.pdf",
                              title = "${strings.staffAttendanceTitle} • $monthKey",
                              subtitle = "${business.legalName} | ${payrollRows.size} staff | Total Net Due: ${GstCalculator.formatInr(totalPayable)}",
                              headers = listOf("Staff", "Days", "Gross", "Paid", "Net Due"),
                              rows = rows,
                            ).onFailure { onShowMessage("PDF export failed: ${it.message}") }
                          },
                          modifier = Modifier.weight(1f).testTag("attendance_export_pdf_btn"),
                        ) { Text(strings.exportPdfLabel, maxLines = 1) }
                      }
                    }
                  }
                }
              }

              items(payrollRows, key = { it.staffId }) { p ->
                val member = activeStaff.first { it.id == p.staffId }
                FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(p.staffName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                          "P+WO: ${p.effectivePresentDays}d • PL: ${p.paidLeaveDays}d • A: ${p.absentDays}d",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      Column(horizontalAlignment = Alignment.End) {
                        Text("Net Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Text(
                          GstCalculator.formatInr(p.netBalanceDuePaise),
                          style = TabularMoneyMedium,
                          color = if (p.netBalanceDuePaise > 0L) ledgerColors.pay else ledgerColors.collect,
                          maxLines = 1,
                          softWrap = false,
                        )
                      }
                    }
                    Text(
                      "Earned: ${GstCalculator.formatInr(p.baseEarnedPaise)} • OT: +${GstCalculator.formatInr(p.overtimePaise)} • Adv/Ded: -${GstCalculator.formatInr(p.advancesAndDeductionsPaise)} • Paid: ${GstCalculator.formatInr(p.salaryPaidPaise)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Button(
                        onClick = { salaryTarget = member to "SALARY" },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).testTag("pay_salary_${member.name}"),
                      ) {
                        Icon(Icons.Filled.Payments, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.paySalaryLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                      }
                      OutlinedButton(
                        onClick = { salaryTarget = member to "ADVANCE" },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                      ) { Text(strings.advanceBonusLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                      if (business != null) {
                        IconButton(onClick = {
                          InvoicePdfGenerator.generateAndSharePayslipPdf(
                            context = context,
                            business = business,
                            staffName = p.staffName,
                            staffRole = p.role,
                            monthKey = monthKey,
                            presentDays = p.effectivePresentDays,
                            absentDays = p.absentDays,
                            paidLeaveDays = p.paidLeaveDays,
                            dailyRatePaise = p.dailyRatePaise,
                            earnedBasePaise = p.baseEarnedPaise,
                            overtimePaise = p.overtimePaise,
                            bonusPaise = p.bonusPaise,
                            advanceAndDeductionsPaise = p.advancesAndDeductionsPaise,
                            salaryPaidPaise = p.salaryPaidPaise,
                            netPayablePaise = p.netBalanceDuePaise,
                          ).onFailure { onShowMessage("Payslip PDF error: ${it.message}") }
                        }) {
                          Icon(Icons.Filled.PictureAsPdf, contentDescription = "Share Payslip PDF")
                        }
                      }
                    }
                  }
                }
              }
            }

            2 -> {
              item {
                Text("Staff Wage Rates (Tap to Edit)", style = MaterialTheme.typography.titleMedium)
              }
              items(activeStaff, key = { "rate_${it.id}" }) { member ->
                FlobizSectionCard(
                  onClick = { rateTarget = member },
                  modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                ) {
                  Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(member.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text("${member.role} • Cycle: ${member.salaryCycle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${GstCalculator.formatInr(member.dailyRatePaise)}/day", style = TabularMoneyMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, softWrap = false)
                  }
                }
              }
              item {
                Text("Recent Salary & Advance Entries (${salaryPayments.size})", style = MaterialTheme.typography.titleMedium)
              }
              items(salaryPayments.take(30), key = { it.id }) { entry ->
                FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                  Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("${entry.staffName} • ${entry.entryType}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text("${entry.monthKey} • ${entry.paymentMode}${if (entry.notes.isNotBlank()) " • ${entry.notes}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    StatusPill(
                      text = GstCalculator.formatInr(entry.amountPaise),
                      containerColor = if (entry.entryType == "ADVANCE" || entry.entryType == "DEDUCTION") ledgerColors.gstContainer else ledgerColors.collectContainer,
                      contentColor = if (entry.entryType == "ADVANCE" || entry.entryType == "DEDUCTION") ledgerColors.onGstContainer else ledgerColors.onCollectContainer,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  overtimeTarget?.let { member ->
    val mark = attendanceList.firstOrNull { !it.deleted && it.staffId == member.id && it.dateKey == dateKey }
    var minsText by remember { mutableStateOf((mark?.overtimeMinutes ?: 60).toString()) }
    val existingOtPay = mark?.overtimePayPaise ?: 0L
    var payText by remember { mutableStateOf(if (existingOtPay > 0L) GstCalculator.paiseToPlainRupees(existingOtPay) else "150") }
    AlertDialog(
      onDismissRequest = { overtimeTarget = null },
      title = { Text("Overtime • ${member.name} ($dateKey)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = minsText,
            onValueChange = { minsText = it },
            label = { Text("Overtime Minutes") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = payText,
            onValueChange = { payText = it },
            label = { Text("Overtime Pay (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(onClick = {
          onMarkAttendance(
            member,
            dateKey,
            mark?.status ?: "PRESENT",
            minsText.toIntOrNull() ?: 0,
            GstCalculator.parseRupeesToPaise(payText),
            mark?.notes.orEmpty(),
          )
          overtimeTarget = null
        }) { Text("Save OT") }
      },
      dismissButton = { TextButton(onClick = { overtimeTarget = null }) { Text(strings.cancelLabel) } },
    )
  }

  salaryTarget?.let { (member, initialType) ->
    var entryType by remember { mutableStateOf(initialType) }
    var amountText by remember { mutableStateOf("") }
    var selectedAccountId by remember(bankAccounts) { mutableStateOf(bankAccounts.firstOrNull()?.id.orEmpty()) }
    var notes by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { salaryTarget = null },
      title = { Text("${strings.payrollTabLabel} • ${member.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("SALARY", "ADVANCE", "BONUS", "DEDUCTION").forEach { t ->
              FilterChip(selected = entryType == t, onClick = { entryType = t }, label = { Text(t) })
            }
          }
          OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (bankAccounts.isNotEmpty()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              bankAccounts.forEach { acc ->
                FilterChip(selected = selectedAccountId == acc.id, onClick = { selectedAccountId = acc.id }, label = { Text(acc.aliasName) })
              }
            }
          }
          OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(onClick = {
          val paise = GstCalculator.parseRupeesToPaise(amountText)
          if (paise > 0L) {
            onRecordSalaryEntry(member, monthKey, entryType, paise, "CASH", selectedAccountId, notes)
            salaryTarget = null
          }
        }) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { salaryTarget = null }) { Text(strings.cancelLabel) } },
    )
  }

  rateTarget?.let { member ->
    var rateText by remember { mutableStateOf(GstCalculator.paiseToPlainRupees(member.dailyRatePaise)) }
    var cycle by remember { mutableStateOf(member.salaryCycle) }
    AlertDialog(
      onDismissRequest = { rateTarget = null },
      title = { Text("Salary Rate • ${member.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = rateText,
            onValueChange = { rateText = it },
            label = { Text("Daily Wage Rate (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("MONTHLY", "WEEKLY", "DAILY").forEach { c ->
              FilterChip(selected = cycle == c, onClick = { cycle = c }, label = { Text(c) })
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          onUpdateStaffRate(member, GstCalculator.parseRupeesToPaise(rateText), cycle)
          rateTarget = null
        }) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { rateTarget = null }) { Text(strings.cancelLabel) } },
    )
  }
}
