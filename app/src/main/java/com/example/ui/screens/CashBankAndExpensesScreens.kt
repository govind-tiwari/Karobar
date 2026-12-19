package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BankAccountEntity
import com.example.data.local.CashBankTxnEntity
import com.example.data.local.ExpenseEntity
import com.example.data.remote.FreePublicApis
import com.example.domain.GstCalculator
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
) {
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showAddAccount by remember { mutableStateOf(false) }
  var showTxnSheet by remember { mutableStateOf(false) }

  val totalBalance = remember(accounts) { accounts.sumOf { it.currentBalancePaise } }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Cash & Bank") },
        navigationIcon = {
          IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      FloatingActionButton(onClick = { showAddAccount = true }) {
        Icon(Icons.Filled.Add, contentDescription = "Add Account")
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { showTxnSheet = true },
                enabled = accounts.isNotEmpty(),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                Spacer(modifier = Modifier.padding(4.dp))
                Text("Add / Reduce / Transfer")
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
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
            Text(GstCalculator.formatInr(acc.currentBalancePaise), style = TabularMoneyMedium)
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

  if (showAddAccount) {
    AddBankAccountSheet(
      onDismiss = { showAddAccount = false },
      onSave = { type, alias, masked, ifsc, bank, branch, upi, openBal ->
        onSaveAccount(type, alias, masked, ifsc, bank, branch, upi, openBal)
        showAddAccount = false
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBankAccountSheet(
  onDismiss: () -> Unit,
  onSave: (String, String, String, String, String, String, String, Long) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var accountType by remember { mutableStateOf("BANK") }
  var aliasName by remember { mutableStateOf("") }
  var accountNo by remember { mutableStateOf("") }
  var ifsc by remember { mutableStateOf("") }
  var bankName by remember { mutableStateOf("") }
  var branchName by remember { mutableStateOf("") }
  var upiId by remember { mutableStateOf("") }
  var openingRupees by remember { mutableStateOf("") }
  var lookupMsg by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Add Cash / Bank / UPI Account", style = MaterialTheme.typography.titleLarge)
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("BANK", "CASH", "UPI").forEachIndexed { idx, t ->
          SegmentedButton(
            selected = accountType == t,
            onClick = { accountType = t },
            shape = SegmentedButtonDefaults.itemShape(idx, 3),
          ) { Text(t) }
        }
      }
      OutlinedTextField(value = aliasName, onValueChange = { aliasName = it }, label = { Text("Account Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      if (accountType == "BANK") {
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
        OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = branchName, onValueChange = { branchName = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = accountNo, onValueChange = { accountNo = it }, label = { Text("Account No (last 4 or masked)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      }
      if (accountType != "CASH") {
        OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      }
      OutlinedTextField(
        value = openingRupees,
        onValueChange = { openingRupees = it },
        label = { Text("Opening Balance (₹)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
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
) {
  val ledgerColors = LocalLedgerColors.current
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
  var showAdd by remember { mutableStateOf(false) }
  var selectedCatFilter by remember { mutableStateOf("ALL") }

  val totalExp = remember(expenses) { expenses.sumOf { it.amountPaise } }
  val categories = remember(expenses) { listOf("ALL") + expenses.map { it.categoryName }.distinct().sorted() }
  val filtered = remember(expenses, selectedCatFilter) {
    if (selectedCatFilter == "ALL") expenses else expenses.filter { it.categoryName == selectedCatFilter }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Business Expenses") },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, contentDescription = "Add Expense") }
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
    val presetCats = listOf("Rent", "Electricity & Utilities", "Salary & Wages", "Transport & Freight", "Office Supplies", "Marketing", "Tea & Refreshments", "Repair & Maintenance")
    var categoryName by remember { mutableStateOf(presetCats.first()) }
    var partyName by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var gstBps by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf("CASH") }
    var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = { showAdd = false }) {
      Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Record Expense", style = MaterialTheme.typography.titleLarge)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          presetCats.forEach { c -> FilterChip(selected = categoryName == c, onClick = { categoryName = c }, label = { Text(c) }) }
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
        ) { Text("Save Expense") }
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}
