package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
  onShowMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showAddAccount by remember { mutableStateOf(false) }
  var editingAccount by remember { mutableStateOf<BankAccountEntity?>(null) }
  var showTxnSheet by remember { mutableStateOf(false) }
  var reconRows by remember { mutableStateOf<List<BankStatementRow>?>(null) }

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

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.cashAndBank) },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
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
            Text("Total Cash & Bank Balance", style = MaterialTheme.typography.labelMedium)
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
                Text("Transfer / Entry")
              }
              OutlinedButton(
                onClick = { csvPickerLauncher.launch("text/*") },
                modifier = Modifier.testTag("reconcile_bank_csv_btn"),
              ) {
                Icon(Icons.Filled.UploadFile, contentDescription = "Reconcile CSV")
                Spacer(modifier = Modifier.padding(2.dp))
                Text("CSV Recon")
              }
            }
          }
        }
      }

      item {
        Text("Accounts (${accounts.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
      }

      items(accounts, key = { it.id }) { acc ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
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
              Row {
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
                    Icon(Icons.Filled.ReceiptLong, contentDescription = "Share Receipt PDF")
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
        Text("Recent Transactions (${txns.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
      }

      items(txns.take(40), key = { it.id }) { t ->
        val accName = accounts.firstOrNull { it.id == t.accountId }?.aliasName ?: "Account"
        val isIn = t.txnType in listOf("ADD", "PAYMENT_IN")
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${t.txnType} • $accName", style = MaterialTheme.typography.titleSmall)
              Text(
                "${dateFmt.format(Date(t.txnDateMs))}${if (t.notes.isNotBlank()) " • ${t.notes}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              GstCalculator.formatInr(if (isIn) t.amountPaise else -t.amountPaise, includeSign = true),
              style = TabularMoneyMedium,
              color = if (isIn) ledgerColors.collect else ledgerColors.pay,
            )
          }
        }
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
      onSave = { type, alias, masked, ifsc, bank, branch, upi, openBal ->
        if (editTarget != null && onUpdateAccount != null) {
          onUpdateAccount(editTarget, type, alias, masked, ifsc, bank, branch, upi)
        } else {
          onSaveAccount(type, alias, masked, ifsc, bank, branch, upi, openBal)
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
        Button(onClick = { reconRows = null }) { Text("Close") }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBankAccountSheet(
  existing: BankAccountEntity? = null,
  onDismiss: () -> Unit,
  onSave: (String, String, String, String, String, String, String, Long) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var accountType by remember(existing) { mutableStateOf(existing?.accountType ?: "BANK") }
  var aliasName by remember(existing) { mutableStateOf(existing?.aliasName ?: "") }
  var accountNo by remember(existing) { mutableStateOf(existing?.accountNoMasked ?: "") }
  var ifsc by remember(existing) { mutableStateOf(existing?.ifsc ?: "") }
  var bankName by remember(existing) { mutableStateOf(existing?.bankName ?: "") }
  var branchName by remember(existing) { mutableStateOf(existing?.branchName ?: "") }
  var upiId by remember(existing) { mutableStateOf(existing?.upiId ?: "") }
  var openingRupees by remember(existing) {
    mutableStateOf(
      existing?.openingBalancePaise?.takeIf { it != 0L }?.let { GstCalculator.paiseToPlainRupees(it) } ?: ""
    )
  }
  var lookupMsg by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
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
            onClick = {
              scope.launch {
                FreePublicApis.lookupIfsc(ifsc).fold(
                  onSuccess = {
                    bankName = it.bankName
                    branchName = it.branch
                    if (aliasName.isBlank()) aliasName = "${it.bankName} (${it.city})"
                    lookupMsg = "Verified: ${it.bankName}, ${it.branch}"
                  },
                  onFailure = { lookupMsg = it.message ?: "Lookup failed" },
                )
              }
            },
          ) {
            Icon(Icons.Filled.Search, contentDescription = null)
            Spacer(modifier = Modifier.padding(2.dp))
            Text("IFSC")
          }
        }
        lookupMsg?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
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
      Button(
        onClick = {
          onSave(accountType, aliasName, accountNo, ifsc, bankName, branchName, upiId, GstCalculator.parseRupeesToPaise(openingRupees))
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
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showAdd by remember { mutableStateOf(false) }
  var selectedCatFilter by remember { mutableStateOf("ALL") }

  val totalExp = remember(expenses) { expenses.sumOf { it.amountPaise } }
  val savedExpCats = remember(savedCategories) {
    savedCategories.filter { it.categoryType == "EXPENSE" }.map { it.name }
  }
  val categories = remember(expenses, savedExpCats) {
    listOf("ALL") + (expenses.map { it.categoryName } + savedExpCats).distinct().sorted()
  }
  val filtered = remember(expenses, selectedCatFilter) {
    if (selectedCatFilter == "ALL") expenses else expenses.filter { it.categoryName == selectedCatFilter }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings.expenses) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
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
            Text("Total Recorded Expenses", style = MaterialTheme.typography.labelMedium)
            Text(GstCalculator.formatInr(totalExp), style = TabularMoneyLarge, color = ledgerColors.pay)
          }
        }
      }

      item {
        Row(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          categories.forEach { cat ->
            FilterChip(selected = selectedCatFilter == cat, onClick = { selectedCatFilter = cat }, label = { Text(cat) })
          }
        }
      }

      items(filtered, key = { it.id }) { exp ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${exp.categoryName} • ${exp.expenseNumber}", style = MaterialTheme.typography.titleSmall)
              Text(
                "${dateFmt.format(Date(exp.expenseDateMs))} • ${exp.paymentMode}${if (exp.partyName.isNotBlank()) " • ${exp.partyName}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (exp.notes.isNotBlank()) Text(exp.notes, style = MaterialTheme.typography.labelSmall)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(GstCalculator.formatInr(exp.amountPaise), style = TabularMoneyMedium, color = ledgerColors.pay)
              if (exp.gstPaise > 0) Text("Incl. GST ${GstCalculator.formatInr(exp.gstPaise)}", style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = { onDeleteExpense(exp) }) {
              Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Expense")
            }
          }
        }
      }
    }
  }

  if (showAdd) {
    val presetCats =
      (listOf("Rent", "Electricity & Utilities", "Salary & Wages", "Transport & Freight", "Office Supplies", "Marketing", "Tea & Refreshments", "Repair & Maintenance") + savedExpCats).distinct()
    var categoryName by remember { mutableStateOf(presetCats.first()) }
    var partyName by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var gstBps by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf("CASH") }
    var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    var notes by remember { mutableStateOf("") }
    var showCreateExpCat by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = { showAdd = false }) {
      Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(strings.recordExpense, style = MaterialTheme.typography.titleLarge)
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
        OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Total Amount (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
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
            onSaveExpense(categoryName, partyName, mode, accountId, GstCalculator.parseRupeesToPaise(amountStr), gstBps, notes)
            showAdd = false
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
}
