package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CashBankTxnEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentEntity
import com.example.data.remote.FreePublicApis
import com.example.domain.BankStatementRow
import com.example.domain.GstCalculator
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashBankScreen(
  accounts: List<BankAccountEntity>,
  txns: List<CashBankTxnEntity>,
  onBack: () -> Unit,
  onSaveAccount: (
    accountType: String,
    aliasName: String,
    accountNoMasked: String,
    ifsc: String,
    bankName: String,
    branchName: String,
    upiId: String,
    openingBalancePaise: Long,
  ) -> Unit,
  onRecordTxn: (
    accountId: String,
    counterAccountId: String,
    txnType: String,
    amountPaise: Long,
    notes: String,
  ) -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
  payments: List<PaymentEntity> = emptyList(),
  business: BusinessEntity? = null,
  onUpdateAccount: ((
    existing: BankAccountEntity,
    accountType: String,
    aliasName: String,
    accountNoMasked: String,
    ifsc: String,
    bankName: String,
    branchName: String,
    upiId: String,
  ) -> Unit)? = null,
  onDeleteAccount: ((BankAccountEntity) -> Unit)? = null,
  onUpdateChequeStatus: (paymentId: String, newStatus: String) -> Unit = { _, _ -> },
  onParseBankCsv: (String) -> List<BankStatementRow> = { emptyList() },
  onAdjustBalance: ((BankAccountEntity, Long, String) -> Unit)? = null,
  onLinkPaymentsToAccount: ((List<String>, String) -> Unit)? = null,
  onDeleteCashBankTxn: ((String) -> Unit)? = null,
  onUpdateCashBankTxn: ((CashBankTxnEntity, Long, String) -> Unit)? = null,
  onRecordLoanEmi: ((loanAccount: BankAccountEntity, sourceAccountId: String, principalPaise: Long, interestPaise: Long, notes: String) -> Unit)? = null,
  onShowMessage: (String) -> Unit = {},
  onSaveAccountWithLoanTerms: ((
    accountType: String,
    aliasName: String,
    accountNoMasked: String,
    ifsc: String,
    bankName: String,
    branchName: String,
    upiId: String,
    openingBalancePaise: Long,
    loanInterestRateBps: Int,
    loanTenureMonths: Int,
    loanEmiDay: Int,
  ) -> Unit)? = null,
  onUpdateAccountWithLoanTerms: ((
    existing: BankAccountEntity,
    accountType: String,
    aliasName: String,
    accountNoMasked: String,
    ifsc: String,
    bankName: String,
    branchName: String,
    upiId: String,
    loanInterestRateBps: Int,
    loanTenureMonths: Int,
    loanEmiDay: Int,
  ) -> Unit)? = null,
  entitlement: com.example.domain.EntitlementState = com.example.domain.EntitlementState(billingEnforcementEnabled = false),
  onRequestUpgrade: ((com.example.domain.GatedFeature) -> Unit)? = null,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showAddAccount by remember { mutableStateOf(false) }
  var editingAccount by remember { mutableStateOf<BankAccountEntity?>(null) }
  var adjustingAccount by remember { mutableStateOf<BankAccountEntity?>(null) }
  var emiLoanAccount by remember { mutableStateOf<BankAccountEntity?>(null) }
  var detailTxn by remember { mutableStateOf<CashBankTxnEntity?>(null) }
  var editingTxn by remember { mutableStateOf<CashBankTxnEntity?>(null) }
  var selectedAccountFilterId by remember { mutableStateOf<String?>(null) }
  var showUnlinkedSheet by remember { mutableStateOf(false) }
  var showTxnSheet by remember { mutableStateOf(false) }
  var reconRows by remember { mutableStateOf<List<BankStatementRow>?>(null) }
  val unlinkedPayments = remember(payments) {
    payments.filter { !it.deleted && it.accountId.isBlank() && it.chequeStatus == "CLEARED" }
  }

  val csvPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
        }.fold(
          onSuccess = { text ->
            val parsed = onParseBankCsv(text)
            if (parsed.isEmpty()) {
              onShowMessage("No valid rows found in CSV (expected Date,Description,Amount,CR/DR)")
            } else {
              reconRows = parsed
            }
          },
          onFailure = { onShowMessage("Unable to read CSV: ${it.message}") },
        )
      }
    }

  val totalBalance = remember(accounts) { accounts.filter { it.accountType != "LOAN" }.sumOf { it.currentBalancePaise } }
  val cheques = remember(payments) { payments.filter { !it.deleted && it.paymentMode == "CHEQUE" } }
  val filteredTxns = remember(txns, selectedAccountFilterId) {
    if (selectedAccountFilterId == null) txns
    else txns.filter { it.accountId == selectedAccountFilterId || it.counterAccountId == selectedAccountFilterId }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.cashAndBank) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingAccount = null
          showAddAccount = true
        },
        modifier = Modifier.testTag("add_bank_account_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = strings.addAccount)
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        top = innerPadding.calculateTopPadding() + 12.dp,
        bottom = innerPadding.calculateBottomPadding() + 88.dp,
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
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.totalCashBankLabel, style = MaterialTheme.typography.labelMedium)
            Text(
              GstCalculator.formatInr(totalBalance),
              style = TabularMoneyLarge,
              color = if (totalBalance >= 0L) ledgerColors.collect else ledgerColors.pay,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { showTxnSheet = true },
                enabled = accounts.isNotEmpty(),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                Spacer(modifier = Modifier.padding(3.dp))
                Text(strings.transferEntryLabel)
              }
              OutlinedButton(
                onClick = {
                  if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BANK_RECON_AND_LOANS, entitlement)) {
                    onRequestUpgrade?.invoke(com.example.domain.GatedFeature.BANK_RECON_AND_LOANS)
                    return@OutlinedButton
                  }
                  csvPickerLauncher.launch("text/*")
                },
                modifier = Modifier.testTag("reconcile_bank_csv_btn"),
              ) {
                Icon(Icons.Filled.UploadFile, contentDescription = "Reconcile CSV")
                Spacer(modifier = Modifier.padding(2.dp))
                Text("CSV Recon")
              }
            }
            if (unlinkedPayments.isNotEmpty() && onLinkPaymentsToAccount != null && accounts.isNotEmpty()) {
              OutlinedButton(
                onClick = { showUnlinkedSheet = true },
                modifier = Modifier.fillMaxWidth().testTag("link_unlinked_payments_btn"),
              ) {
                Text("Link ${unlinkedPayments.size} Unlinked ${if (unlinkedPayments.size == 1) "Payment" else "Payments"} to Account")
              }
            }
          }
        }
      }

      item {
        Text("Accounts (${accounts.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
      }

      items(accounts, key = { it.id }) { acc ->
        val isFilteredAcc = selectedAccountFilterId == acc.id
        Card(
          colors = CardDefaults.cardColors(
            containerColor = if (isFilteredAcc) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
          ),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(if (isFilteredAcc) 1.5.dp else 1.dp, if (isFilteredAcc) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().clickable {
            selectedAccountFilterId = if (selectedAccountFilterId == acc.id) null else acc.id
          }.testTag("bank_acc_card_${acc.aliasName}"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column {
                Text(acc.aliasName, style = MaterialTheme.typography.titleSmall)
                Text(
                  listOfNotNull(
                    acc.accountType,
                    acc.bankName.takeIf { it.isNotBlank() },
                    acc.ifsc.takeIf { it.isNotBlank() },
                    acc.upiId.takeIf { it.isNotBlank() },
                  ).joinToString(" • "),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(GstCalculator.formatInr(acc.currentBalancePaise), style = TabularMoneyMedium)
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (business != null) {
                  IconButton(
                    onClick = {
                      val accTxns = txns.filter { it.accountId == acc.id || it.counterAccountId == acc.id }
                      InvoicePdfGenerator.generateAndShareAccountPassbookPdf(context, business, acc, accTxns)
                        .onFailure { onShowMessage("Passbook PDF error: ${it.message}") }
                    },
                    modifier = Modifier.testTag("passbook_pdf_${acc.aliasName}"),
                  ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = strings.passbookStatementLabel)
                  }
                }
                if (acc.accountType == "LOAN" && onRecordLoanEmi != null) {
                  TextButton(
                    onClick = { emiLoanAccount = acc },
                    modifier = Modifier.testTag("loan_emi_btn_${acc.aliasName}"),
                  ) {
                    Text("EMI")
                  }
                }
                if (onAdjustBalance != null) {
                  TextButton(onClick = { adjustingAccount = acc }, modifier = Modifier.testTag("adjust_bal_${acc.aliasName}")) {
                    Text("Adjust")
                  }
                }
                if (onUpdateAccount != null) {
                  IconButton(onClick = { editingAccount = acc }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${acc.aliasName}")
                  }
                }
                if (onDeleteAccount != null && !acc.isDefault) {
                  IconButton(onClick = { onDeleteAccount(acc) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${acc.aliasName}")
                  }
                }
              }
              if (business != null) {
                TextButton(
                  onClick = {
                    val accTxns = txns.filter { it.accountId == acc.id || it.counterAccountId == acc.id }.sortedBy { it.txnDateMs }
                    val csv = buildString {
                      appendLine("Date,Type,Notes,AmountRupees")
                      accTxns.forEach { t ->
                        val sign = if (t.txnType == "ADD" || t.txnType == "PAYMENT_IN") "" else "-"
                        appendLine("${dateFmt.format(Date(t.txnDateMs))},${t.txnType},\"${t.notes.replace("\"", "\"\"")}\",$sign${GstCalculator.paiseToPlainRupees(t.amountPaise)}")
                      }
                    }
                    InvoicePdfGenerator.shareExportFile(
                      context = context,
                      fileName = "passbook_${acc.aliasName.replace(Regex("[^A-Za-z0-9]"), "_").take(16)}.csv",
                      mimeType = "text/csv",
                      content = csv,
                      chooserTitle = "Export ${acc.aliasName} Passbook CSV",
                    )
                  },
                  modifier = Modifier.testTag("passbook_csv_${acc.aliasName}"),
                ) { Text("Export CSV") }
              }
            }
          }
        }
      }

      if (cheques.isNotEmpty()) {
        item {
          Text("${strings.chequesTrackerLabel} (${cheques.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
        }
        items(cheques, key = { it.id }) { chq ->
          val statusColor =
            when (chq.chequeStatus) {
              "CLEARED" -> ledgerColors.collectContainer to ledgerColors.onCollectContainer
              "BOUNCED" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
              else -> ledgerColors.gstContainer to ledgerColors.onGstContainer
            }
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${chq.partyName} (${chq.direction})", style = MaterialTheme.typography.titleSmall)
                  Text(
                    listOfNotNull(
                      chq.bankName.takeIf { it.isNotBlank() },
                      chq.referenceNo.takeIf { it.isNotBlank() }?.let { "#$it" },
                      chq.chequeDateMs?.let { "Chq: ${dateFmt.format(Date(it))}" },
                    ).joinToString(" • ").ifBlank { dateFmt.format(Date(chq.paymentDateMs)) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(GstCalculator.formatInr(chq.amountPaise), style = TabularMoneyMedium)
                  StatusPill(text = chq.chequeStatus, containerColor = statusColor.first, contentColor = statusColor.second)
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (chq.chequeStatus != "CLEARED") {
                  OutlinedButton(
                    onClick = { onUpdateChequeStatus(chq.id, "CLEARED") },
                    modifier = Modifier.testTag("clear_cheque_${chq.id}"),
                  ) { Text("Clear") }
                }
                if (chq.chequeStatus != "BOUNCED") {
                  OutlinedButton(
                    onClick = { onUpdateChequeStatus(chq.id, "BOUNCED") },
                    modifier = Modifier.testTag("bounce_cheque_${chq.id}"),
                  ) { Text("Bounce") }
                }
                if (business != null) {
                  OutlinedButton(
                    onClick = {
                      InvoicePdfGenerator.generateAndSharePaymentReceiptPdf(context, business, chq, null)
                        .onFailure { onShowMessage("PDF failed: ${it.message}") }
                    },
                  ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "Share Receipt PDF")
                    Spacer(modifier = Modifier.padding(2.dp))
                    Text("Receipt")
                  }
                }
              }
            }
          }
        }
      }

      item {
        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            "Transactions (${filteredTxns.size})",
            style = MaterialTheme.typography.titleMedium,
          )
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = selectedAccountFilterId == null,
              onClick = { selectedAccountFilterId = null },
              label = { Text(strings.allAccountsLabel) },
              modifier = Modifier.testTag("txn_filter_all_accounts"),
            )
            accounts.forEach { a ->
              FilterChip(
                selected = selectedAccountFilterId == a.id,
                onClick = { selectedAccountFilterId = if (selectedAccountFilterId == a.id) null else a.id },
                label = { Text(a.aliasName) },
                modifier = Modifier.testTag("txn_filter_acc_${a.aliasName}"),
              )
            }
          }
        }
      }

      items(filteredTxns.take(40), key = { it.id }) { t ->
        val accName = accounts.firstOrNull { it.id == t.accountId }?.aliasName ?: "Account"
        val isIn = t.txnType in listOf("ADD", "PAYMENT_IN")
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().clickable { detailTxn = t },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${t.txnType} • $accName", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(
                "${dateFmt.format(Date(t.txnDateMs))}${if (t.notes.isNotBlank()) " • ${t.notes}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              GstCalculator.formatInr(if (isIn) t.amountPaise else -t.amountPaise, includeSign = true),
              style = TabularMoneyMedium,
              color = if (isIn) ledgerColors.collect else ledgerColors.pay,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }
    }
  }

  detailTxn?.let { txn ->
    val accName = accounts.firstOrNull { it.id == txn.accountId }?.aliasName ?: "Account"
    val destName = accounts.firstOrNull { it.id == txn.counterAccountId }?.aliasName.orEmpty()
    val canReverse = txn.voucherId.isBlank() && onDeleteCashBankTxn != null
    AlertDialog(
      onDismissRequest = { detailTxn = null },
      title = { Text("${txn.txnType} • $accName") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Amount: ${GstCalculator.formatInr(txn.amountPaise)}", style = TabularMoneyMedium)
          Text("Date: ${dateFmt.format(Date(txn.txnDateMs))}", style = MaterialTheme.typography.bodySmall)
          if (destName.isNotBlank()) Text("To Account: $destName", style = MaterialTheme.typography.bodySmall)
          if (txn.notes.isNotBlank()) Text("Notes: ${txn.notes}", style = MaterialTheme.typography.bodySmall)
          if (!canReverse && txn.voucherId.isNotBlank()) {
            Text("Linked to a voucher/expense — edit or delete the source voucher instead.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      },
      confirmButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (canReverse && onUpdateCashBankTxn != null) {
            OutlinedButton(
              onClick = {
                editingTxn = txn
                detailTxn = null
              },
              modifier = Modifier.testTag("edit_cashbank_txn_btn"),
            ) { Text(strings.editLabel) }
          }
          if (canReverse && onDeleteCashBankTxn != null) {
            Button(
              onClick = {
                onDeleteCashBankTxn(txn.id)
                detailTxn = null
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
              ),
            ) { Text(strings.reverseLabel) }
          } else {
            TextButton(onClick = { detailTxn = null }) { Text(strings.closeLabel) }
          }
        }
      },
      dismissButton = {
        if (canReverse) TextButton(onClick = { detailTxn = null }) { Text(strings.closeLabel) }
      },
    )
  }

  editingTxn?.let { txn ->
    var amtText by remember(txn.id) { mutableStateOf(GstCalculator.paiseToPlainRupees(txn.amountPaise)) }
    var noteText by remember(txn.id) { mutableStateOf(txn.notes) }
    AlertDialog(
      onDismissRequest = { editingTxn = null },
      title = { Text("Edit ${txn.txnType} Entry") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = amtText,
            onValueChange = { amtText = it },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_cashbank_amt_input"),
          )
          OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text("Notes") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_cashbank_note_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val newAmt = GstCalculator.parseRupeesToPaise(amtText)
            if (newAmt > 0L) {
              onUpdateCashBankTxn?.invoke(txn, newAmt, noteText)
              editingTxn = null
            }
          },
          modifier = Modifier.testTag("save_cashbank_txn_edit_btn"),
        ) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { editingTxn = null }) { Text(strings.cancelLabel) } },
    )
  }

  emiLoanAccount?.let { loanAcc ->
    val defaultRateStr = if (loanAcc.loanInterestRateBps > 0) String.format(Locale.ENGLISH, "%.2f", loanAcc.loanInterestRateBps / 100.0) else "10.5"
    val defaultTenureStr = if (loanAcc.loanTenureMonths > 0) loanAcc.loanTenureMonths.toString() else "24"
    var rateText by remember(loanAcc.id) { mutableStateOf(defaultRateStr) }
    var tenureMonthsText by remember(loanAcc.id) { mutableStateOf(defaultTenureStr) }
    var showAmortization by remember(loanAcc.id) { mutableStateOf(false) }
    val principalBalance = kotlin.math.abs(loanAcc.currentBalancePaise).coerceAtLeast(100_00L)
    val annualRate = rateText.toDoubleOrNull()?.coerceIn(0.0, 60.0) ?: 10.5
    val months = tenureMonthsText.toIntOrNull()?.coerceIn(1, 360) ?: 24
    val monthlyRate = annualRate / 12.0 / 100.0
    val pRupees = principalBalance / 100.0
    val emiRupees =
      if (monthlyRate <= 0.0) pRupees / months
      else {
        val factor = Math.pow(1.0 + monthlyRate, months.toDouble())
        (pRupees * monthlyRate * factor) / (factor - 1.0)
      }
    val estInterestPaise = kotlin.math.round(pRupees * monthlyRate * 100.0).toLong().coerceAtLeast(0L)
    val estEmiPaise = kotlin.math.round(emiRupees * 100.0).toLong().coerceAtLeast(estInterestPaise)
    val estPrincipalPaise = (estEmiPaise - estInterestPaise).coerceAtLeast(0L)

    var principalInput by remember(loanAcc.id, months, annualRate) { mutableStateOf(GstCalculator.paiseToPlainRupees(estPrincipalPaise)) }
    var interestInput by remember(loanAcc.id, months, annualRate) { mutableStateOf(GstCalculator.paiseToPlainRupees(estInterestPaise)) }
    val sourceOptions = remember(accounts, loanAcc.id) { accounts.filter { it.id != loanAcc.id && it.accountType != "LOAN" } }
    var selectedSourceId by remember(loanAcc.id) { mutableStateOf(sourceOptions.firstOrNull()?.id.orEmpty()) }
    var emiNotes by remember(loanAcc.id) { mutableStateOf("Monthly EMI") }

    AlertDialog(
      onDismissRequest = { emiLoanAccount = null },
      title = { Text("${strings.recordEmiLabel} • ${loanAcc.aliasName}") },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Loan Balance: ${GstCalculator.formatInr(loanAcc.currentBalancePaise)}", style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = rateText,
              onValueChange = { rateText = it },
              label = { Text("Rate % p.a.") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = tenureMonthsText,
              onValueChange = { tenureMonthsText = it.filter { c -> c.isDigit() } },
              label = { Text("Tenure (mo)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          Text(
            "Suggested EMI: ${GstCalculator.formatInr(estEmiPaise)} (Principal ${GstCalculator.formatInr(estPrincipalPaise)} + Interest ${GstCalculator.formatInr(estInterestPaise)})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = principalInput,
              onValueChange = { principalInput = it },
              label = { Text("Principal (₹)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("emi_principal_input"),
            )
            OutlinedTextField(
              value = interestInput,
              onValueChange = { interestInput = it },
              label = { Text("Interest (₹)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("emi_interest_input"),
            )
          }
          if (sourceOptions.isNotEmpty()) {
            Text("Pay From Account", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              sourceOptions.forEach { s ->
                FilterChip(selected = selectedSourceId == s.id, onClick = { selectedSourceId = s.id }, label = { Text(s.aliasName) })
              }
            }
          }
          OutlinedTextField(value = emiNotes, onValueChange = { emiNotes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          TextButton(
            onClick = { showAmortization = !showAmortization },
            modifier = Modifier.testTag("toggle_amortization_btn"),
          ) { Text(if (showAmortization) "Hide ${strings.amortizationScheduleLabel}" else "View ${strings.amortizationScheduleLabel}") }
          if (showAmortization) {
            var remP = pRupees
            val previewCount = minOf(months, 12)
            for (mIdx in 1..previewCount) {
              val mInt = remP * monthlyRate
              val mPrin = (emiRupees - mInt).coerceAtLeast(0.0).coerceAtMost(remP)
              remP = (remP - mPrin).coerceAtLeast(0.0)
              Text(
                "Mo $mIdx: EMI ₹${String.format(Locale.ENGLISH, "%.0f", emiRupees)} (P ₹${String.format(Locale.ENGLISH, "%.0f", mPrin)} + I ₹${String.format(Locale.ENGLISH, "%.0f", mInt)}) • Bal ₹${String.format(Locale.ENGLISH, "%.0f", remP)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onRecordLoanEmi?.invoke(
              loanAcc,
              selectedSourceId,
              GstCalculator.parseRupeesToPaise(principalInput),
              GstCalculator.parseRupeesToPaise(interestInput),
              emiNotes,
            )
            emiLoanAccount = null
          },
          modifier = Modifier.testTag("confirm_record_emi_btn"),
        ) { Text("Record EMI") }
      },
      dismissButton = { TextButton(onClick = { emiLoanAccount = null }) { Text(strings.cancelLabel) } },
    )
  }

  adjustingAccount?.let { acc ->
    var targetBalStr by remember { mutableStateOf(GstCalculator.paiseToPlainRupees(acc.currentBalancePaise)) }
    var adjNote by remember { mutableStateOf("Balance Reconciliation") }
    AlertDialog(
      onDismissRequest = { adjustingAccount = null },
      title = { Text("Adjust Balance • ${acc.aliasName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Current: ${GstCalculator.formatInr(acc.currentBalancePaise)}", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(
            value = targetBalStr,
            onValueChange = { targetBalStr = it },
            label = { Text("Actual Closing Balance (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("adjust_account_balance_input"),
          )
          OutlinedTextField(value = adjNote, onValueChange = { adjNote = it }, label = { Text("Reason / Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(onClick = {
          onAdjustBalance?.invoke(acc, GstCalculator.parseRupeesToPaise(targetBalStr), adjNote)
          adjustingAccount = null
        }, modifier = Modifier.testTag("confirm_adjust_account_btn")) { Text(strings.saveLabel) }
      },
      dismissButton = { TextButton(onClick = { adjustingAccount = null }) { Text(strings.cancelLabel) } },
    )
  }

  if (showUnlinkedSheet && onLinkPaymentsToAccount != null && accounts.isNotEmpty()) {
    val pickedPayIds = remember { mutableStateListOf<String>().apply { addAll(unlinkedPayments.map { it.id }) } }
    var targetAccId by remember { mutableStateOf(accounts.first().id) }
    ModalBottomSheet(onDismissRequest = { showUnlinkedSheet = false }) {
      Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Link Unlinked Payments (${unlinkedPayments.size})", style = MaterialTheme.typography.titleLarge)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          accounts.forEach { a -> FilterChip(selected = targetAccId == a.id, onClick = { targetAccId = a.id }, label = { Text(a.aliasName) }) }
        }
        LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          items(unlinkedPayments, key = { it.id }) { pay ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Text("${pay.partyName} • ${pay.paymentMode}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
              Text(GstCalculator.formatInr(pay.amountPaise), style = TabularMoneyMedium, maxLines = 1, softWrap = false)
            }
          }
        }
        Button(
          onClick = {
            onLinkPaymentsToAccount(pickedPayIds.toList(), targetAccId)
            showUnlinkedSheet = false
          },
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Link All to Account") }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }

  if (showAddAccount || editingAccount != null) {
    val editTarget = editingAccount
    AddBankAccountSheet(
      existing = editTarget,
      onDismiss = {
        showAddAccount = false
        editingAccount = null
      },
      onSave = { type, alias, masked, ifsc, bank, branch, upi, openBal, rateBps, tenureMo, emiDay ->
        if (editTarget != null) {
          if (
            type == "LOAN" &&
              editTarget.accountType != "LOAN" &&
              !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BANK_RECON_AND_LOANS, entitlement)
          ) {
            onRequestUpgrade?.invoke(com.example.domain.GatedFeature.BANK_RECON_AND_LOANS)
            return@AddBankAccountSheet
          }
          if (onUpdateAccountWithLoanTerms != null) {
            onUpdateAccountWithLoanTerms(editTarget, type, alias, masked, ifsc, bank, branch, upi, rateBps, tenureMo, emiDay)
          } else {
            onUpdateAccount?.invoke(editTarget, type, alias, masked, ifsc, bank, branch, upi)
          }
        } else {
          if (type == "LOAN" && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BANK_RECON_AND_LOANS, entitlement)) {
            onRequestUpgrade?.invoke(com.example.domain.GatedFeature.BANK_RECON_AND_LOANS)
            return@AddBankAccountSheet
          }
          if (onSaveAccountWithLoanTerms != null) {
            onSaveAccountWithLoanTerms(type, alias, masked, ifsc, bank, branch, upi, openBal, rateBps, tenureMo, emiDay)
          } else {
            onSaveAccount(type, alias, masked, ifsc, bank, branch, upi, openBal)
          }
        }
        showAddAccount = false
        editingAccount = null
      },
    )
  }

  if (showTxnSheet && accounts.isNotEmpty()) {
    CashBankTxnSheet(
      accounts = accounts,
      onDismiss = { showTxnSheet = false },
      onSave = { accId, counterId, type, amt, notes ->
        onRecordTxn(accId, counterId, type, amt, notes)
        showTxnSheet = false
      },
    )
  }

  reconRows?.let { rows ->
    val matchedCount = rows.count { it.matchedLocally }
    AlertDialog(
      onDismissRequest = { reconRows = null },
      title = { Text("Bank CSV Reconciliation (${matchedCount}/${rows.size} matched)") },
      text = {
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          items(rows) { r ->
            Column {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${r.dateText} • ${if (r.isCredit) "CR" else "DR"}", style = MaterialTheme.typography.labelMedium)
                Text(
                  if (r.matchedLocally) "MATCHED" else "UNMATCHED",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (r.matchedLocally) ledgerColors.collect else ledgerColors.pay,
                )
              }
              Text("${r.description} • ${GstCalculator.formatInr(r.amountPaise)}", style = MaterialTheme.typography.bodySmall)
              HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = { reconRows = null }) { Text(strings.closeLabel) }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBankAccountSheet(
  existing: BankAccountEntity? = null,
  onDismiss: () -> Unit,
  onSave: (String, String, String, String, String, String, String, Long, Int, Int, Int) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var accountType by remember(existing) { mutableStateOf(existing?.accountType ?: "BANK") }
  var aliasName by remember(existing) { mutableStateOf(existing?.aliasName ?: "") }
  var accountNo by remember(existing) { mutableStateOf(existing?.accountNoMasked ?: "") }
  var ifsc by remember(existing) { mutableStateOf(existing?.ifsc ?: "") }
  var bankName by remember(existing) { mutableStateOf(existing?.bankName ?: "") }
  var branchName by remember(existing) { mutableStateOf(existing?.branchName ?: "") }
  var upiId by remember(existing) { mutableStateOf(existing?.upiId ?: "") }
  var loanRateStr by remember(existing) {
    mutableStateOf(existing?.loanInterestRateBps?.takeIf { it > 0 }?.let { String.format(Locale.ENGLISH, "%.2f", it / 100.0) } ?: "10.5")
  }
  var loanTenureStr by remember(existing) {
    mutableStateOf(existing?.loanTenureMonths?.takeIf { it > 0 }?.toString() ?: "24")
  }
  var loanEmiDayStr by remember(existing) {
    mutableStateOf((existing?.loanEmiDay ?: 5).toString())
  }
  var openingRupees by remember(existing) {
    mutableStateOf(
      existing?.openingBalancePaise?.takeIf { it != 0L }?.let { GstCalculator.paiseToPlainRupees(it) } ?: ""
    )
  }
  var lookupMsg by remember { mutableStateOf<String?>(null) }
  var lookupIsError by remember { mutableStateOf(false) }
  var isLookingUpIfsc by remember { mutableStateOf(false) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(if (existing == null) "Add Cash / Bank / Loan Account" else "Edit Account", style = MaterialTheme.typography.titleLarge)
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("BANK", "CASH", "UPI", "LOAN").forEachIndexed { idx, t ->
          SegmentedButton(
            selected = accountType == t,
            onClick = { accountType = t },
            shape = SegmentedButtonDefaults.itemShape(idx, 4),
          ) { Text(t) }
        }
      }
      OutlinedTextField(value = aliasName, onValueChange = { aliasName = it }, label = { Text("Account Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      if (accountType == "BANK" || accountType == "LOAN") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = ifsc,
            onValueChange = { ifsc = it.uppercase().take(11) },
            label = { Text("IFSC Code") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedButton(
            enabled = !isLookingUpIfsc,
            onClick = {
              val cleanIfsc = ifsc.trim().uppercase()
              if (cleanIfsc.length != 11) {
                lookupIsError = true
                lookupMsg = "Enter valid 11-character IFSC (e.g. HDFC0001234)"
                return@OutlinedButton
              }
              isLookingUpIfsc = true
              lookupIsError = false
              lookupMsg = null
              scope.launch {
                FreePublicApis.lookupIfsc(cleanIfsc).fold(
                  onSuccess = {
                    isLookingUpIfsc = false
                    lookupIsError = false
                    bankName = it.bankName
                    branchName = it.branch
                    if (aliasName.isBlank()) aliasName = "${it.bankName} (${it.city})"
                    lookupMsg = "Verified: ${it.bankName}, ${it.branch}"
                  },
                  onFailure = {
                    isLookingUpIfsc = false
                    lookupIsError = true
                    lookupMsg = it.message ?: "Lookup failed. Check connection or enter bank manually."
                  },
                )
              }
            },
          ) {
            if (isLookingUpIfsc) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.Filled.Search, contentDescription = null)
            }
            Spacer(modifier = Modifier.padding(2.dp))
            Text(if (isLookingUpIfsc) "..." else "IFSC")
          }
        }
        lookupMsg?.let {
          Text(
            it,
            style = MaterialTheme.typography.labelSmall,
            color = if (lookupIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          )
        }
        OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank / Lender Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = branchName, onValueChange = { branchName = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = accountNo, onValueChange = { accountNo = it }, label = { Text("Account / Loan No") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      }
      if (accountType != "CASH" && accountType != "LOAN") {
        OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      }
      if (existing == null) {
        OutlinedTextField(
          value = openingRupees,
          onValueChange = { openingRupees = it },
          label = { Text(if (accountType == "LOAN") "Opening Principal (e.g. -50000 for payable)" else "Opening Balance (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (accountType == "LOAN") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = loanRateStr,
            onValueChange = { loanRateStr = it },
            label = { Text("Interest % p.a.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = loanTenureStr,
            onValueChange = { loanTenureStr = it.filter { c -> c.isDigit() } },
            label = { Text("Tenure (mo)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = loanEmiDayStr,
            onValueChange = { loanEmiDayStr = it.filter { c -> c.isDigit() }.take(2) },
            label = { Text("EMI Day") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(0.8f),
          )
        }
      }
      Button(
        onClick = {
          val rateBps = ((loanRateStr.toDoubleOrNull() ?: 0.0) * 100.0).toInt().coerceIn(0, 6000)
          val tenureMo = loanTenureStr.toIntOrNull()?.coerceIn(0, 360) ?: 0
          val emiDay = loanEmiDayStr.toIntOrNull()?.coerceIn(1, 28) ?: 5
          onSave(accountType, aliasName, accountNo, ifsc, bankName, branchName, upiId, GstCalculator.parseRupeesToPaise(openingRupees), rateBps, tenureMo, emiDay)
        },
        modifier = Modifier.fillMaxWidth(),
      ) { Text("Save Account") }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CashBankTxnSheet(
  accounts: List<BankAccountEntity>,
  onDismiss: () -> Unit,
  onSave: (String, String, String, Long, String) -> Unit,
) {
  var txnType by remember { mutableStateOf("ADD") }
  var selectedAccId by remember { mutableStateOf(accounts.first().id) }
  var destAccId by remember { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.first().id) }
  var amountStr by remember { mutableStateOf("") }
  var notes by remember { mutableStateOf("") }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Cash & Bank Entry", style = MaterialTheme.typography.titleLarge)
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("ADD", "REDUCE", "TRANSFER").forEachIndexed { idx, t ->
          SegmentedButton(selected = txnType == t, onClick = { txnType = t }, shape = SegmentedButtonDefaults.itemShape(idx, 3)) { Text(t) }
        }
      }
      Text("Source Account", style = MaterialTheme.typography.labelMedium)
      Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        accounts.forEach { acc ->
          FilterChip(selected = selectedAccId == acc.id, onClick = { selectedAccId = acc.id }, label = { Text(acc.aliasName) })
        }
      }
      if (txnType == "TRANSFER" && accounts.size > 1) {
        Text("Destination Account", style = MaterialTheme.typography.labelMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          accounts.filter { it.id != selectedAccId }.forEach { acc ->
            FilterChip(selected = destAccId == acc.id, onClick = { destAccId = acc.id }, label = { Text(acc.aliasName) })
          }
        }
      }
      OutlinedTextField(
        value = amountStr,
        onValueChange = { amountStr = it },
        label = { Text("Amount (₹) *") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      Button(
        onClick = { onSave(selectedAccId, if (txnType == "TRANSFER") destAccId else "", txnType, GstCalculator.parseRupeesToPaise(amountStr), notes) },
        modifier = Modifier.fillMaxWidth(),
      ) { Text("Record Entry") }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
  expenses: List<ExpenseEntity>,
  accounts: List<BankAccountEntity>,
  onBack: () -> Unit,
  onSaveExpense: (
    categoryName: String,
    partyName: String,
    paymentMode: String,
    accountId: String,
    amountPaise: Long,
    gstRateBps: Int,
    notes: String,
  ) -> Unit,
  onDeleteExpense: (ExpenseEntity) -> Unit,
  savedCategories: List<CategoryEntity> = emptyList(),
  onCreateCategory: ((String) -> Unit)? = null,
  expenseLines: List<com.example.data.local.ExpenseLineEntity> = emptyList(),
  business: BusinessEntity? = null,
  onSaveExpenseWithLines: ((
    categoryName: String,
    partyName: String,
    paymentMode: String,
    accountId: String,
    flatAmountPaise: Long,
    gstRateBps: Int,
    notes: String,
    lines: List<Triple<String, Long, Long>>,
  ) -> Unit)? = null,
  onUpdateExpenseWithLines: ((
    existingExpense: ExpenseEntity,
    categoryName: String,
    partyName: String,
    paymentMode: String,
    accountId: String,
    flatAmountPaise: Long,
    gstRateBps: Int,
    notes: String,
    lines: List<Triple<String, Long, Long>>,
  ) -> Unit)? = null,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showAdd by remember { mutableStateOf(false) }
  var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
  var detailExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
  var pendingDeleteExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
  var selectedCatFilter by remember { mutableStateOf("ALL") }
  var selectedModeFilter by remember { mutableStateOf("ALL") }
  var selectedDateFilter by remember { mutableStateOf("ALL") }
  var expenseQuery by remember { mutableStateOf("") }

  val dateBounds = remember(selectedDateFilter) {
    val now = Calendar.getInstance()
    when (selectedDateFilter) {
      "TODAY" -> {
        val s = (now.clone() as Calendar).apply {
          set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val e = (s.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1); add(Calendar.MILLISECOND, -1) }
        s.timeInMillis to e.timeInMillis
      }
      "THIS_MONTH" -> {
        val s = (now.clone() as Calendar).apply {
          set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val e = (s.clone() as Calendar).apply { add(Calendar.MONTH, 1); add(Calendar.MILLISECOND, -1) }
        s.timeInMillis to e.timeInMillis
      }
      "LAST_30D" -> {
        val e = (now.clone() as Calendar).apply {
          set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }
        val s = (now.clone() as Calendar).apply {
          add(Calendar.DAY_OF_MONTH, -29)
          set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        s.timeInMillis to e.timeInMillis
      }
      "FY" -> {
        val fyStartMonth = (business?.fyStartMonth ?: 4).coerceIn(1, 12) - 1
        val curMonth = now.get(Calendar.MONTH)
        val fyStartYear = if (curMonth >= fyStartMonth) now.get(Calendar.YEAR) else now.get(Calendar.YEAR) - 1
        val s = Calendar.getInstance().apply {
          set(fyStartYear, fyStartMonth, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0)
        }
        val e = (s.clone() as Calendar).apply { add(Calendar.YEAR, 1); add(Calendar.MILLISECOND, -1) }
        s.timeInMillis to e.timeInMillis
      }
      else -> null to null
    }
  }
  val savedExpCats = remember(savedCategories) {
    savedCategories.filter { it.categoryType == "EXPENSE" }.map { it.name }
  }
  val categories = remember(expenses, savedExpCats) {
    listOf("ALL") + (expenses.map { it.categoryName } + savedExpCats).distinct().sorted()
  }
  val filtered = remember(expenses, selectedCatFilter, selectedModeFilter, dateBounds, expenseQuery) {
    val q = expenseQuery.trim()
    val (rangeStart, rangeEnd) = dateBounds
    expenses.filter { exp ->
      val catOk = selectedCatFilter == "ALL" || exp.categoryName == selectedCatFilter
      val modeOk = selectedModeFilter == "ALL" || exp.paymentMode == selectedModeFilter
      val dateOk = (rangeStart == null || exp.expenseDateMs >= rangeStart) &&
        (rangeEnd == null || exp.expenseDateMs <= rangeEnd)
      val queryOk = q.isEmpty() ||
        exp.categoryName.contains(q, ignoreCase = true) ||
        exp.partyName.contains(q, ignoreCase = true) ||
        exp.notes.contains(q, ignoreCase = true) ||
        exp.expenseNumber.contains(q, ignoreCase = true)
      catOk && modeOk && dateOk && queryOk
    }
  }
  val totalExp = remember(filtered) { filtered.sumOf { it.amountPaise } }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.expenses) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel) } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, contentDescription = strings.recordExpense) }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        top = innerPadding.calculateTopPadding() + 12.dp,
        bottom = innerPadding.calculateBottomPadding() + 88.dp,
        start = 16.dp,
        end = 16.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(strings.totalRecordedExpensesLabel, style = MaterialTheme.typography.labelMedium)
            Text(GstCalculator.formatInr(totalExp), style = TabularMoneyLarge, color = ledgerColors.pay)
          }
        }
      }

      item {
        OutlinedTextField(
          value = expenseQuery,
          onValueChange = { expenseQuery = it },
          placeholder = { Text(strings.searchExpensesHint) },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("search_expenses_input"),
        )
      }

      item {
        Row(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          categories.forEach { cat ->
            FilterChip(selected = selectedCatFilter == cat, onClick = { selectedCatFilter = cat }, label = { Text(cat) })
          }
        }
      }

      item {
        Row(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(
            "ALL" to "All Time",
            "TODAY" to "Today",
            "THIS_MONTH" to "This Month",
            "LAST_30D" to "Last 30d",
            "FY" to "FY",
          ).forEach { (key, label) ->
            FilterChip(
              selected = selectedDateFilter == key,
              onClick = { selectedDateFilter = key },
              label = { Text(label, maxLines = 1, softWrap = false) },
              modifier = Modifier.testTag("expense_date_filter_$key"),
            )
          }
        }
      }

      item {
        Row(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("ALL", "CASH", "UPI", "BANK", "CARD").forEach { m ->
            FilterChip(
              selected = selectedModeFilter == m,
              onClick = { selectedModeFilter = m },
              label = { Text(m) },
              modifier = Modifier.testTag("expense_mode_filter_$m"),
            )
          }
        }
      }

      items(filtered, key = { it.id }) { exp ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().clickable { detailExpense = exp },
        ) {
          Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${exp.categoryName} • ${exp.expenseNumber}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(
                "${dateFmt.format(Date(exp.expenseDateMs))} • ${exp.paymentMode}${if (exp.partyName.isNotBlank()) " • ${exp.partyName}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              if (exp.notes.isNotBlank()) Text(exp.notes, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(GstCalculator.formatInr(exp.amountPaise), style = TabularMoneyMedium, color = ledgerColors.pay, maxLines = 1, softWrap = false)
              if (exp.gstPaise > 0) Text("Incl. GST ${GstCalculator.formatInr(exp.gstPaise)}", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
            }
            if (onUpdateExpenseWithLines != null) {
              IconButton(onClick = { editingExpense = exp }) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit Expense")
              }
            }
            IconButton(onClick = { pendingDeleteExpense = exp }) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Expense")
            }
          }
        }
      }
    }
  }

  if (showAdd || editingExpense != null) {
    val editExp = editingExpense
    val initialLines = remember(editExp?.id, expenseLines) {
      if (editExp == null) emptyList()
      else expenseLines.filter { it.expenseId == editExp.id && !it.deleted }
        .map { Triple(it.itemName, GstCalculator.formatQty(it.qtyMilli), GstCalculator.paiseToPlainRupees(it.ratePaise)) }
    }
    val presetCats =
      (listOf("Rent", "Electricity & Utilities", "Salary & Wages", "Transport & Freight", "Office Supplies", "Marketing", "Tea & Refreshments", "Repair & Maintenance") + savedExpCats).distinct()
    var categoryName by remember(editExp) { mutableStateOf(editExp?.categoryName ?: presetCats.first()) }
    var partyName by remember(editExp) { mutableStateOf(editExp?.partyName ?: "") }
    var amountStr by remember(editExp) { mutableStateOf(editExp?.let { GstCalculator.paiseToPlainRupees(it.amountPaise) } ?: "") }
    var gstBps by remember(editExp) { mutableIntStateOf(editExp?.gstRateBps ?: 0) }
    var mode by remember(editExp) { mutableStateOf(editExp?.paymentMode ?: "CASH") }
    var accountId by remember(editExp) { mutableStateOf(editExp?.accountId ?: accounts.firstOrNull()?.id ?: "") }
    var notes by remember(editExp) { mutableStateOf(editExp?.notes ?: "") }
    var showCreateExpCat by remember { mutableStateOf(false) }
    val draftLines = remember(editExp?.id) {
      mutableStateListOf<Triple<String, String, String>>().apply { addAll(initialLines) }
    }

    ModalBottomSheet(onDismissRequest = { showAdd = false; editingExpense = null }) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(if (editExp == null) strings.recordExpense else "Edit Expense • ${editExp.expenseNumber}", style = MaterialTheme.typography.titleLarge)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          presetCats.forEach { c -> FilterChip(selected = categoryName == c, onClick = { categoryName = c }, label = { Text(c) }) }
          if (onCreateCategory != null) {
            FilterChip(
              selected = false,
              onClick = { showCreateExpCat = true },
              label = { Text(strings.createCategory) },
              modifier = Modifier.testTag("create_expense_category_chip"),
            )
          }
        }
        OutlinedTextField(value = categoryName, onValueChange = { categoryName = it }, label = { Text("Category *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (onSaveExpenseWithLines != null) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Itemized Lines (${draftLines.size})", style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { draftLines.add(Triple("", "1", "")) }, modifier = Modifier.testTag("add_expense_line_btn")) {
              Text("+ Add Item Line")
            }
          }
          draftLines.forEachIndexed { idx, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedTextField(value = row.first, onValueChange = { draftLines[idx] = row.copy(first = it) }, label = { Text("Item") }, singleLine = true, modifier = Modifier.weight(1.4f))
              OutlinedTextField(value = row.second, onValueChange = { draftLines[idx] = row.copy(second = it) }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.7f))
              OutlinedTextField(value = row.third, onValueChange = { draftLines[idx] = row.copy(third = it) }, label = { Text("Rate ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.9f))
            }
          }
        }
        OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text(if (draftLines.isEmpty()) "Total Amount (₹) *" else "Flat Override (Optional ₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(0, 500, 1200, 1800, 2800).forEach { bps ->
            FilterChip(selected = gstBps == bps, onClick = { gstBps = bps }, label = { Text("GST ${bps / 100}%") })
          }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("CASH", "UPI", "BANK", "CARD").forEach { m ->
            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
          }
        }
        if (accounts.isNotEmpty()) {
          Text("Deduct From Account", style = MaterialTheme.typography.labelMedium)
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            accounts.forEach { a -> FilterChip(selected = accountId == a.id, onClick = { accountId = a.id }, label = { Text(a.aliasName) }) }
          }
        }
        OutlinedTextField(value = partyName, onValueChange = { partyName = it }, label = { Text("Vendor / Payee (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
          onClick = {
            val parsedLines = draftLines.mapNotNull { (nm, q, r) ->
              if (nm.isBlank()) null
              else Triple(nm, GstCalculator.parseQtyToMilli(q).coerceAtLeast(1000L), GstCalculator.parseRupeesToPaise(r))
            }
            if (editExp != null && onUpdateExpenseWithLines != null) {
              onUpdateExpenseWithLines(editExp, categoryName, partyName, mode, accountId, GstCalculator.parseRupeesToPaise(amountStr), gstBps, notes, parsedLines)
            } else if (onSaveExpenseWithLines != null && draftLines.isNotEmpty()) {
              onSaveExpenseWithLines(categoryName, partyName, mode, accountId, GstCalculator.parseRupeesToPaise(amountStr), gstBps, notes, parsedLines)
            } else {
              onSaveExpense(categoryName, partyName, mode, accountId, GstCalculator.parseRupeesToPaise(amountStr), gstBps, notes)
            }
            showAdd = false
            editingExpense = null
          },
          modifier = Modifier.fillMaxWidth(),
        ) { Text(strings.saveLabel) }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }

    if (showCreateExpCat && onCreateCategory != null) {
      var newCat by remember { mutableStateOf("") }
      AlertDialog(
        onDismissRequest = { showCreateExpCat = false },
        title = { Text("Create Expense Category") },
        text = {
          OutlinedTextField(
            value = newCat,
            onValueChange = { newCat = it },
            label = { Text("Category Name *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("expense_category_name_input"),
          )
        },
        confirmButton = {
          Button(
            onClick = {
              val clean = newCat.trim()
              if (clean.isNotEmpty()) {
                onCreateCategory(clean)
                categoryName = clean
                showCreateExpCat = false
              }
            },
            modifier = Modifier.testTag("confirm_create_expense_category"),
          ) { Text(strings.saveLabel) }
        },
        dismissButton = {
          TextButton(onClick = { showCreateExpCat = false }) { Text(strings.cancelLabel) }
        },
      )
    }
  }

  detailExpense?.let { exp ->
    val linesForExp = remember(expenseLines, exp.id) {
      expenseLines.filter { it.expenseId == exp.id && !it.deleted }
    }
    ModalBottomSheet(onDismissRequest = { detailExpense = null }) {
      Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("${exp.categoryName} • ${exp.expenseNumber}", style = MaterialTheme.typography.titleLarge)
        Text("${dateFmt.format(Date(exp.expenseDateMs))} • ${exp.paymentMode}${if (exp.partyName.isNotBlank()) " • ${exp.partyName}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Total: ${GstCalculator.formatInr(exp.amountPaise)} (GST ITC: ${GstCalculator.formatInr(exp.gstPaise)})", style = TabularMoneyMedium, color = ledgerColors.pay)
        if (linesForExp.isNotEmpty()) {
          Text("Itemized Particulars (${linesForExp.size})", style = MaterialTheme.typography.titleSmall)
          linesForExp.forEach { l ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Text("${l.itemName} (${GstCalculator.formatQty(l.qtyMilli)} x ${GstCalculator.formatInr(l.ratePaise)})", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
              Text(GstCalculator.formatInr(l.amountPaise), style = TabularMoneyMedium, maxLines = 1, softWrap = false)
            }
          }
        }
        if (exp.notes.isNotBlank()) Text("Notes: ${exp.notes}", style = MaterialTheme.typography.bodySmall)
        if (business != null) {
          Button(
            onClick = { InvoicePdfGenerator.generateAndShareExpenseVoucherPdf(context, business, exp, linesForExp) },
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Share Expense Voucher PDF") }
        }
        Spacer(modifier = Modifier.height(14.dp))
      }
    }
  }

  pendingDeleteExpense?.let { exp ->
    AlertDialog(
      onDismissRequest = { pendingDeleteExpense = null },
      title = { Text("Delete Expense?") },
      text = { Text("Delete ${exp.categoryName} (${GstCalculator.formatInr(exp.amountPaise)})? Linked cash/bank adjustment will be reversed.") },
      confirmButton = {
        Button(
          onClick = {
            onDeleteExpense(exp)
            pendingDeleteExpense = null
          },
        ) { Text(strings.deleteLabel) }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteExpense = null }) { Text(strings.cancelLabel) }
      },
    )
  }
}
