package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CashBankTxnEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.ItemGodownStockEntity
import com.example.data.local.ItemSerialEntity
import com.example.data.local.LekhaDao
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.data.local.PartyReminderEntity
import com.example.data.local.PaymentAllocationInput
import com.example.data.local.PaymentEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SyncStatus
import com.example.data.local.UserPreferences
import com.example.data.local.VoucherSequenceEntity
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.FreePublicApis
import com.example.data.remote.SyncSummary
import com.example.domain.BackupAndImportManager
import com.example.domain.GstCalculator
import com.example.domain.IndianStates
import com.example.domain.InvoiceLineInput
import com.example.domain.SupportedCurrencies
import com.example.domain.VoucherType
import com.example.ocr.DeviceContactEntry
import java.util.Calendar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PartyWithBalance(
  val party: PartyEntity,
  val balancePaise: Long, // >0 = To Collect (Receivable), <0 = To Pay (Payable)
  val invoiceCount: Int,
)

data class DailySalePoint(
  val dayLabel: String,
  val totalPaise: Long,
)

data class DashboardMetrics(
  val toCollectPaise: Long = 0L,
  val toPayPaise: Long = 0L,
  val monthSalesPaise: Long = 0L,
  val monthPurchasesPaise: Long = 0L,
  val monthExpensesPaise: Long = 0L,
  val monthGstPaise: Long = 0L,
  val cashAndBankPaise: Long = 0L,
  val lowStockCount: Int = 0,
  val pendingSyncCount: Int = 0,
  val last7DaysSales: List<DailySalePoint> = emptyList(),
)

sealed interface SyncUiState {
  data object Idle : SyncUiState
  data object Syncing : SyncUiState
  data class Synced(val summary: SyncSummary) : SyncUiState
  data class OfflineOrError(val message: String) : SyncUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class LekhaViewModel(
  private val dao: LekhaDao,
  private val syncRepo: FirestoreSyncRepository,
  private val prefs: UserPreferences,
  val currentUserId: String,
) : ViewModel() {

  private val _syncState = MutableStateFlow<SyncUiState>(SyncUiState.Idle)
  val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  private val _fxRates =
    MutableStateFlow(SupportedCurrencies.all.associate { it.code to it.defaultInrRate })
  val fxRates: StateFlow<Map<String, Double>> = _fxRates.asStateFlow()

  val businesses: StateFlow<List<BusinessEntity>> =
    dao.observeBusinesses(currentUserId)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val activeBusiness: StateFlow<BusinessEntity?> =
    combine(businesses, prefs.activeBusinessId(currentUserId)) { list, savedId ->
      list.firstOrNull { it.id == savedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val lastSyncMs: StateFlow<Long> =
    prefs.lastSyncMs(currentUserId)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

  private val activeBusinessIdFlow: Flow<String?> = activeBusiness.map { it?.id }

  private val rawParties: StateFlow<List<PartyEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeParties(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val items: StateFlow<List<ItemEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeItems(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val invoices: StateFlow<List<InvoiceWithLines>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeInvoices(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val deletedInvoices: StateFlow<List<InvoiceWithLines>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeDeletedInvoices(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val payments: StateFlow<List<PaymentEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observePayments(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val categories: StateFlow<List<CategoryEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeCategories(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val godowns: StateFlow<List<GodownEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeGodowns(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val itemGodownStocks: StateFlow<List<ItemGodownStockEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeItemGodownStocks(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val stockMovements: StateFlow<List<StockMovementEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeStockMovements(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val itemSerials: StateFlow<List<ItemSerialEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeItemSerials(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val partyItemPrices: StateFlow<List<PartyItemPriceEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observePartyItemPrices(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val bankAccounts: StateFlow<List<BankAccountEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeBankAccounts(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val cashBankTxns: StateFlow<List<CashBankTxnEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeCashBankTxns(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val expenses: StateFlow<List<ExpenseEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeExpenses(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val partyReminders: StateFlow<List<PartyReminderEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observePartyReminders(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val voucherSequences: StateFlow<List<VoucherSequenceEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observeVoucherSequences(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val partiesWithBalance: StateFlow<List<PartyWithBalance>> =
    combine(rawParties, invoices, payments) { partyList, invList, payList ->
      val activeInvoices = invList.filter { it.invoice.status != "CANCELLED" }
      partyList.map { party ->
        val partyInvs = activeInvoices.filter { it.invoice.partyId == party.id }
        val billedSigned =
          partyInvs.sumOf { iw ->
            val sign = VoucherType.fromCode(iw.invoice.voucherType).partyBalanceSign
            sign.toLong() * iw.invoice.grandTotalPaise
          }
        val partyPays = payList.filter { it.partyId == party.id }
        val paidIn = partyPays.filter { it.direction == "IN" }.sumOf { it.amountPaise }
        val paidOut = partyPays.filter { it.direction == "OUT" }.sumOf { it.amountPaise }
        val balance = party.openingBalancePaise + billedSigned - paidIn + paidOut
        PartyWithBalance(
          party = party,
          balancePaise = balance,
          invoiceCount = partyInvs.size,
        )
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val dashboardMetrics: StateFlow<DashboardMetrics> =
    combine(
      combine(businesses, partiesWithBalance, items, invoices, payments) { b, p, i, inv, pay ->
        Quint(b, p, i, inv, pay)
      },
      combine(bankAccounts, expenses) { accs, exps -> accs to exps },
    ) { core, (accs, exps) ->
      val (bizList, partyBalances, itemList, invList, payList) = core
      val toCollect = partyBalances.filter { it.balancePaise > 0L }.sumOf { it.balancePaise }
      val toPay = partyBalances.filter { it.balancePaise < 0L }.sumOf { -it.balancePaise }

      val cal = Calendar.getInstance()
      cal.set(Calendar.DAY_OF_MONTH, 1)
      cal.set(Calendar.HOUR_OF_DAY, 0)
      cal.set(Calendar.MINUTE, 0)
      cal.set(Calendar.SECOND, 0)
      cal.set(Calendar.MILLISECOND, 0)
      val monthStart = cal.timeInMillis

      val activeInvs = invList.filter { it.invoice.status != "CANCELLED" }
      val salesInvs = activeInvs.filter { it.invoice.voucherType == VoucherType.SALES_INVOICE.code }
      val monthSalesInvs = salesInvs.filter { it.invoice.invoiceDateMs >= monthStart }
      val monthSales = monthSalesInvs.sumOf { it.invoice.grandTotalPaise }
      val monthPurchases =
        activeInvs
          .filter { it.invoice.voucherType == VoucherType.PURCHASE.code && it.invoice.invoiceDateMs >= monthStart }
          .sumOf { it.invoice.grandTotalPaise }
      val monthExpenses =
        exps.filter { !it.deleted && it.expenseDateMs >= monthStart }.sumOf { it.amountPaise }
      val monthGst =
        monthSalesInvs.sumOf { it.invoice.cgstPaise + it.invoice.sgstPaise + it.invoice.igstPaise + it.invoice.cessPaise }
      val cashAndBank = accs.filter { !it.deleted }.sumOf { it.currentBalancePaise }

      val lowStock =
        itemList.count {
          it.itemType == "PRODUCT" && it.stockQtyMilli <= it.lowStockAlertMilli
        }

      val pendingCount =
        bizList.count { it.syncStatus != SyncStatus.SYNCED } +
          partyBalances.count { it.party.syncStatus != SyncStatus.SYNCED } +
          itemList.count { it.syncStatus != SyncStatus.SYNCED } +
          invList.count { it.invoice.syncStatus != SyncStatus.SYNCED } +
          payList.count { it.syncStatus != SyncStatus.SYNCED } +
          exps.count { it.syncStatus != SyncStatus.SYNCED } +
          accs.count { it.syncStatus != SyncStatus.SYNCED }

      val dailyBuckets = buildLast7DaysBuckets(salesInvs)

      DashboardMetrics(
        toCollectPaise = toCollect,
        toPayPaise = toPay,
        monthSalesPaise = monthSales,
        monthPurchasesPaise = monthPurchases,
        monthExpensesPaise = monthExpenses,
        monthGstPaise = monthGst,
        cashAndBankPaise = cashAndBank,
        lowStockCount = lowStock,
        pendingSyncCount = pendingCount,
        last7DaysSales = dailyBuckets,
      )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

  init {
    syncNow(silent = true)
  }

  fun clearSnackbar() {
    _snackbarMessage.value = null
  }

  fun postMessage(message: String) {
    _snackbarMessage.value = message
  }

  fun selectBusiness(businessId: String) {
    viewModelScope.launch {
      prefs.setActiveBusinessId(currentUserId, businessId)
      syncRepo.ensureUserProfile(currentUserId, businessId)
    }
  }

  fun syncNow(silent: Boolean = false) {
    viewModelScope.launch {
      _syncState.value = SyncUiState.Syncing
      val result = syncRepo.syncBidirectional(currentUserId)
      result.fold(
        onSuccess = { summary ->
          prefs.setLastSyncMs(currentUserId, summary.syncedAtMs)
          _syncState.value = SyncUiState.Synced(summary)
          if (!silent) {
            _snackbarMessage.value =
              "Cloud sync complete (${summary.pushedCount} uploaded, ${summary.pulledCount} restored)"
          }
        },
        onFailure = { error ->
          Log.w("LekhaVM", "Sync deferred (offline or unavailable): ${error.message}")
          _syncState.value =
            SyncUiState.OfflineOrError(error.localizedMessage ?: "Saved offline; sync pending")
          if (!silent) {
            _snackbarMessage.value = "Saved offline. Will sync when connected."
          }
        },
      )
    }
  }

  fun refreshFxRates() {
    viewModelScope.launch {
      FreePublicApis.fetchInrRates().fold(
        onSuccess = { map ->
          _fxRates.value = map
          _snackbarMessage.value = "Exchange rates updated (${map.size} currencies)"
        },
        onFailure = { _snackbarMessage.value = "Using offline FX rates" },
      )
    }
  }

  fun saveBusiness(
    existingId: String?,
    legalName: String,
    tradeName: String,
    phone: String,
    email: String,
    gstin: String,
    gstRegistered: Boolean,
    stateCode: String,
    address: String,
    invoicePrefix: String,
    nextInvoiceNumber: Long,
    upiId: String,
    terms: String,
    onDone: () -> Unit = {},
  ) {
    val cleanName = legalName.trim()
    if (cleanName.isEmpty()) {
      _snackbarMessage.value = "Business legal name is required"
      return
    }
    val cleanGstin = gstin.trim().uppercase()
    if (cleanGstin.isNotEmpty() && !IndianStates.isValidGstin(cleanGstin)) {
      _snackbarMessage.value = "Enter a valid 15-character GSTIN or leave blank"
      return
    }
    val state = IndianStates.findByCode(stateCode) ?: IndianStates.findByCode("27")!!
    viewModelScope.launch {
      val existing = existingId?.let { dao.getBusinessById(it) }
      val id = existingId ?: LekhaDao.newId()
      val now = System.currentTimeMillis()
      val entity =
        (existing ?: BusinessEntity(id = id, userId = currentUserId, legalName = cleanName)).copy(
          id = id,
          userId = currentUserId,
          legalName = cleanName.take(120),
          tradeName = tradeName.trim().take(120),
          phone = phone.trim().take(20),
          email = email.trim().take(120),
          gstin = cleanGstin,
          gstRegistered = gstRegistered || cleanGstin.isNotEmpty(),
          stateCode = state.code,
          stateName = state.name,
          address = address.trim().take(300),
          invoicePrefix = invoicePrefix.trim().ifBlank { "LB-" }.take(16),
          nextInvoiceNumber = nextInvoiceNumber.coerceAtLeast(1L),
          upiId = upiId.trim().take(100),
          termsAndConditions = terms.trim().take(500),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      dao.upsertBusiness(entity)
      if (existing == null) {
        // Seed default Cash account and Main Godown for new business
        dao.upsertBankAccount(
          BankAccountEntity(
            id = LekhaDao.newId(),
            userId = currentUserId,
            businessId = id,
            accountType = "CASH",
            aliasName = "Cash in Hand",
            isDefault = true,
            clientUpdatedAtMs = now,
          )
        )
        dao.upsertGodown(
          GodownEntity(
            id = LekhaDao.newId(),
            userId = currentUserId,
            businessId = id,
            name = "Main Godown",
            isDefault = true,
            clientUpdatedAtMs = now,
          )
        )
      }
      prefs.setActiveBusinessId(currentUserId, id)
      syncNow(silent = true)
      _snackbarMessage.value = if (existingId == null) "Business created" else "Business updated"
      onDone()
    }
  }

  fun updateBusinessBranding(
    logoPath: String? = null,
    signaturePath: String? = null,
    selectedThemeId: String? = null,
    themeColorHex: String? = null,
    isGodownEnabled: Boolean? = null,
    loyaltyEnabled: Boolean? = null,
    loyaltyPointsPer100Rs: Int? = null,
    fyStartMonth: Int? = null,
    gstRegType: String? = null,
  ) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      dao.upsertBusiness(
        biz.copy(
          logoPath = logoPath ?: biz.logoPath,
          signaturePath = signaturePath ?: biz.signaturePath,
          selectedThemeId = selectedThemeId ?: biz.selectedThemeId,
          themeColorHex = themeColorHex ?: biz.themeColorHex,
          isGodownEnabled = isGodownEnabled ?: biz.isGodownEnabled,
          loyaltyEnabled = loyaltyEnabled ?: biz.loyaltyEnabled,
          loyaltyPointsPer100Rs = loyaltyPointsPer100Rs ?: biz.loyaltyPointsPer100Rs,
          fyStartMonth = fyStartMonth ?: biz.fyStartMonth,
          gstRegType = gstRegType ?: biz.gstRegType,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Business preferences updated"
    }
  }

  fun closeFinancialYear(newPrefix: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      val cleanPrefix = newPrefix.trim().ifBlank { "LB-FY-" }.take(16)
      dao.upsertBusiness(
        biz.copy(
          invoicePrefix = cleanPrefix,
          nextInvoiceNumber = 1L,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      for (vt in VoucherType.entries) {
        val fy = currentFiscalYearLabel(biz.fyStartMonth)
        dao.upsertVoucherSequence(
          VoucherSequenceEntity(
            id = "${biz.id}:${vt.code}:$fy",
            userId = currentUserId,
            businessId = biz.id,
            voucherType = vt.code,
            fiscalYear = fy,
            prefix = if (vt == VoucherType.SALES_INVOICE) cleanPrefix else "${vt.defaultPrefix}$fy-",
            nextSeq = 1L,
          )
        )
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Financial year rolled over with prefix $cleanPrefix"
    }
  }

  private fun currentFiscalYearLabel(fyStartMonth: Int): String {
    val cal = Calendar.getInstance()
    val y = cal.get(Calendar.YEAR)
    val m = cal.get(Calendar.MONTH) + 1
    val startY = if (m >= fyStartMonth) y else y - 1
    return "${startY % 100}${(startY + 1) % 100}"
  }

  fun saveParty(
    existingId: String?,
    name: String,
    partyType: String,
    phone: String,
    email: String,
    gstin: String,
    stateCode: String,
    billingAddress: String,
    openingBalancePaise: Long,
    creditLimitPaise: Long,
    pan: String = "",
    creditPeriodDays: Int = 15,
    categoryId: String = "",
    shippingAddress: String = "",
    notes: String = "",
    onDone: (PartyEntity) -> Unit = {},
  ) {
    val biz = activeBusiness.value ?: return
    val cleanName = name.trim()
    if (cleanName.isEmpty()) {
      _snackbarMessage.value = "Party name is required"
      return
    }
    val cleanGstin = gstin.trim().uppercase()
    if (cleanGstin.isNotEmpty() && !IndianStates.isValidGstin(cleanGstin)) {
      _snackbarMessage.value = "Enter a valid 15-character GSTIN"
      return
    }
    val state = IndianStates.findByCode(stateCode) ?: IndianStates.findByCode(biz.stateCode)!!
    viewModelScope.launch {
      val existing = existingId?.let { dao.getPartyById(it) }
      val party =
        (existing ?: PartyEntity(id = existingId ?: LekhaDao.newId(), userId = currentUserId, businessId = biz.id, name = cleanName)).copy(
          id = existingId ?: existing?.id ?: LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          name = cleanName.take(120),
          partyType = partyType,
          phone = phone.trim().take(20),
          email = email.trim().take(120),
          gstin = cleanGstin,
          stateCode = state.code,
          stateName = state.name,
          billingAddress = billingAddress.trim().take(300),
          openingBalancePaise = openingBalancePaise,
          creditLimitPaise = creditLimitPaise.coerceAtLeast(0L),
          pan = pan.trim().uppercase().take(10),
          creditPeriodDays = creditPeriodDays.coerceAtLeast(0),
          categoryId = categoryId,
          shippingAddress = shippingAddress.trim().take(300),
          notes = notes.trim().take(500),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      dao.upsertParty(party)
      syncNow(silent = true)
      _snackbarMessage.value = if (existingId == null) "Party added" else "Party updated"
      onDone(party)
    }
  }

  fun deleteParty(party: PartyEntity) {
    viewModelScope.launch {
      dao.upsertParty(
        party.copy(
          deleted = true,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Party removed"
    }
  }

  fun saveItem(
    existingId: String?,
    name: String,
    itemType: String,
    sku: String,
    hsnSac: String,
    unit: String,
    salePricePaise: Long,
    purchasePricePaise: Long,
    taxRateBps: Int,
    taxInclusive: Boolean,
    stockQtyMilli: Long,
    lowStockAlertMilli: Long,
    categoryId: String = "",
    mrpPaise: Long = 0L,
    wholesalePricePaise: Long = 0L,
    wholesaleMinQtyMilli: Long = 0L,
    cessRateBps: Int = 0,
    barcodeValue: String = "",
    altUnit: String = "",
    altUnitConversionMilli: Long = 1000L,
    batchNo: String = "",
    serialTracking: Boolean = false,
    onDone: (ItemEntity) -> Unit = {},
  ) {
    val biz = activeBusiness.value ?: return
    val cleanName = name.trim()
    if (cleanName.isEmpty()) {
      _snackbarMessage.value = "Item name is required"
      return
    }
    viewModelScope.launch {
      val existing = existingId?.let { dao.getItemById(it) }
      val item =
        (existing ?: ItemEntity(id = existingId ?: LekhaDao.newId(), userId = currentUserId, businessId = biz.id, name = cleanName)).copy(
          id = existingId ?: existing?.id ?: LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          name = cleanName.take(120),
          itemType = itemType,
          sku = sku.trim().take(40),
          hsnSac = hsnSac.trim().take(12),
          unit = unit.trim().ifBlank { "PCS" }.take(20),
          salePricePaise = salePricePaise.coerceAtLeast(0L),
          purchasePricePaise = purchasePricePaise.coerceAtLeast(0L),
          taxRateBps = taxRateBps.coerceIn(0, 4000),
          taxInclusive = taxInclusive,
          stockQtyMilli = stockQtyMilli,
          lowStockAlertMilli = lowStockAlertMilli.coerceAtLeast(0L),
          categoryId = categoryId,
          mrpPaise = mrpPaise.coerceAtLeast(0L),
          wholesalePricePaise = wholesalePricePaise.coerceAtLeast(0L),
          wholesaleMinQtyMilli = wholesaleMinQtyMilli.coerceAtLeast(0L),
          cessRateBps = cessRateBps.coerceIn(0, 10000),
          barcodeValue = barcodeValue.trim().take(64),
          altUnit = altUnit.trim().take(20),
          altUnitConversionMilli = altUnitConversionMilli.coerceAtLeast(1L),
          batchNo = batchNo.trim().take(64),
          serialTracking = serialTracking,
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      dao.upsertItem(item)
      syncNow(silent = true)
      _snackbarMessage.value = if (existingId == null) "Item saved" else "Item updated"
      onDone(item)
    }
  }

  fun adjustItemStock(item: ItemEntity, deltaMilli: Long, remarks: String = "Manual stock adjustment") {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      dao.upsertItem(
        item.copy(
          stockQtyMilli = (item.stockQtyMilli + deltaMilli).coerceAtLeast(0L),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
      dao.upsertStockMovement(
        StockMovementEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = item.businessId,
          itemId = item.id,
          movementType = if (deltaMilli >= 0) "ADJUST_IN" else "ADJUST_OUT",
          qtyDeltaMilli = deltaMilli,
          unitCostPaise = item.purchasePricePaise,
          remarks = remarks.take(300),
          occurredAtMs = now,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Stock updated for ${item.name}"
    }
  }

  fun bulkUpdateItemsGstRate(itemIds: Set<String>, newTaxRateBps: Int) {
    if (itemIds.isEmpty()) return
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      for (id in itemIds) {
        val it = dao.getItemById(id) ?: continue
        dao.upsertItem(
          it.copy(
            taxRateBps = newTaxRateBps.coerceIn(0, 4000),
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Updated GST rate on ${itemIds.size} items"
    }
  }

  fun deleteItem(item: ItemEntity) {
    viewModelScope.launch {
      dao.upsertItem(
        item.copy(
          deleted = true,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Item removed"
    }
  }

  fun createInvoice(
    party: PartyEntity,
    lines: List<InvoiceLineInput>,
    gstInvoice: Boolean,
    invoiceDiscountPaise: Long,
    additionalChargesPaise: Long,
    autoRoundOff: Boolean,
    paidAtCreationPaise: Long,
    paymentMode: String,
    notes: String,
    onCreated: (String) -> Unit,
  ) {
    createVoucher(
      voucherType = VoucherType.SALES_INVOICE,
      party = party,
      lines = lines,
      gstInvoice = gstInvoice,
      invoiceDiscountPaise = invoiceDiscountPaise,
      additionalChargesPaise = additionalChargesPaise,
      autoRoundOff = autoRoundOff,
      paidAtCreationPaise = paidAtCreationPaise,
      paymentMode = paymentMode,
      notes = notes,
      onCreated = onCreated,
    )
  }

  fun createVoucher(
    voucherType: VoucherType,
    party: PartyEntity,
    lines: List<InvoiceLineInput>,
    gstInvoice: Boolean,
    invoiceDiscountPaise: Long,
    additionalChargesPaise: Long,
    autoRoundOff: Boolean,
    paidAtCreationPaise: Long,
    paymentMode: String,
    notes: String,
    tdsRateBps: Int = 0,
    tcsRateBps: Int = 0,
    taxSourceName: String = "",
    currencyCode: String = "INR",
    exchangeRate: Double = 1.0,
    godownId: String = "",
    accountId: String = "",
    sourceVoucherId: String = "",
    onCreated: (String) -> Unit,
  ) {
    val biz = activeBusiness.value ?: return
    if (lines.isEmpty()) {
      _snackbarMessage.value = "Add at least one item to create ${voucherType.shortLabel}"
      return
    }
    viewModelScope.launch {
      val calc =
        GstCalculator.calculateInvoice(
          lines = lines,
          businessStateCode = biz.stateCode,
          partyStateCode = party.stateCode,
          gstInvoice = gstInvoice,
          invoiceDiscountPaise = invoiceDiscountPaise,
          additionalChargesPaise = additionalChargesPaise,
          autoRoundOff = autoRoundOff,
          tdsRateBps = tdsRateBps,
          tcsRateBps = tcsRateBps,
        )
      val clampedPaid =
        if (voucherType.partyBalanceSign == 0) 0L
        else paidAtCreationPaise.coerceIn(0L, calc.grandTotalPaise)
      val status =
        when {
          voucherType.partyBalanceSign == 0 -> "OPEN"
          calc.grandTotalPaise == 0L || clampedPaid >= calc.grandTotalPaise -> "PAID"
          clampedPaid > 0L -> "PARTIAL"
          else -> "UNPAID"
        }

      val fy = currentFiscalYearLabel(biz.fyStartMonth)
      val seqId = "${biz.id}:${voucherType.code}:$fy"
      val existingSeq = dao.getVoucherSequence(seqId)
      val prefix: String
      val seq: Long
      if (voucherType == VoucherType.SALES_INVOICE) {
        prefix = biz.invoicePrefix
        seq = biz.nextInvoiceNumber.coerceAtLeast(1L)
      } else {
        prefix = existingSeq?.prefix ?: voucherType.defaultPrefix
        seq = (existingSeq?.nextSeq ?: 1L).coerceAtLeast(1L)
        dao.upsertVoucherSequence(
          VoucherSequenceEntity(
            id = seqId,
            userId = currentUserId,
            businessId = biz.id,
            voucherType = voucherType.code,
            fiscalYear = fy,
            prefix = prefix,
            nextSeq = seq + 1L,
          )
        )
      }

      val invNumber = "$prefix${seq.toString().padStart(4, '0')}"
      val invId = LekhaDao.newId()
      val now = System.currentTimeMillis()
      val dueMs = now + party.creditPeriodDays.coerceAtLeast(1).toLong() * 86_400_000L

      val invEntity =
        InvoiceEntity(
          id = invId,
          userId = currentUserId,
          businessId = biz.id,
          partyId = party.id,
          partyName = party.name,
          partyGstin = party.gstin,
          partyStateCode = party.stateCode,
          invoiceNumber = invNumber,
          invoiceSeq = seq,
          invoiceDateMs = now,
          dueDateMs = dueMs,
          supplyType = calc.supplyType.name,
          gstInvoice = gstInvoice,
          subtotalPaise = calc.subtotalPaise,
          discountPaise = calc.totalDiscountPaise,
          additionalChargesPaise = calc.additionalChargesPaise,
          cgstPaise = calc.cgstPaise,
          sgstPaise = calc.sgstPaise,
          igstPaise = calc.igstPaise,
          roundOffPaise = calc.roundOffPaise,
          grandTotalPaise = calc.grandTotalPaise,
          paidPaise = clampedPaid,
          status = status,
          notes = notes.trim().take(500),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
          voucherType = voucherType.code,
          sourceVoucherId = sourceVoucherId,
          tdsPaise = calc.tdsPaise,
          tcsPaise = calc.tcsPaise,
          taxSourceName = taxSourceName.take(64),
          cessPaise = calc.cessPaise,
          currencyCode = currencyCode.take(8),
          exchangeRateMicros = (exchangeRate * 1_000_000.0).toLong().coerceAtLeast(1L),
          godownId = godownId,
        )

      val lineEntities =
        calc.lines.map { c ->
          InvoiceLineEntity(
            id = LekhaDao.newId(),
            invoiceId = invId,
            itemId = c.itemId,
            name = c.name,
            hsnSac = c.hsnSac,
            unit = c.unit,
            qtyMilli = c.qtyMilli,
            ratePaise = c.ratePaise,
            discountPaise = c.discountPaise,
            taxRateBps = c.taxRateBps,
            taxablePaise = c.taxablePaise,
            cgstPaise = c.cgstPaise,
            sgstPaise = c.sgstPaise,
            igstPaise = c.igstPaise,
            totalPaise = c.totalPaise,
            cessPaise = c.cessPaise,
            freeQtyMilli = c.freeQtyMilli,
            batchNo = c.batchNo,
            serialNumbersJson = c.serialNumbersJson,
            godownId = c.godownId.ifBlank { godownId },
          )
        }

      val payDirection = if (voucherType in listOf(VoucherType.PURCHASE, VoucherType.CREDIT_NOTE)) "OUT" else "IN"
      val upfrontPayment =
        if (clampedPaid > 0L) {
          PaymentEntity(
            id = LekhaDao.newId(),
            userId = currentUserId,
            businessId = biz.id,
            partyId = party.id,
            partyName = party.name,
            invoiceId = invId,
            direction = payDirection,
            paymentMode = paymentMode,
            amountPaise = clampedPaid,
            paymentDateMs = now,
            referenceNo = "",
            notes = "Payment on $invNumber",
            deleted = false,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
            accountId = accountId,
          )
        } else null

      dao.createInvoiceAtomically(invEntity, lineEntities, upfrontPayment)
      syncNow(silent = true)
      _snackbarMessage.value = "${voucherType.shortLabel} $invNumber saved"
      onCreated(invId)
    }
  }

  fun convertVoucherToTarget(
    sourceId: String,
    targetType: VoucherType,
    onConverted: (String) -> Unit,
  ) {
    viewModelScope.launch {
      val src = dao.getInvoiceWithLines(sourceId) ?: return@launch
      val party = dao.getPartyById(src.invoice.partyId) ?: return@launch
      val lineInputs =
        src.lines.map { l ->
          InvoiceLineInput(
            itemId = l.itemId,
            name = l.name,
            hsnSac = l.hsnSac,
            unit = l.unit,
            qtyMilli = l.qtyMilli,
            ratePaise = l.ratePaise,
            discountPaise = l.discountPaise,
            taxRateBps = l.taxRateBps,
            taxInclusive = false,
            freeQtyMilli = l.freeQtyMilli,
            batchNo = l.batchNo,
            godownId = l.godownId,
          )
        }
      createVoucher(
        voucherType = targetType,
        party = party,
        lines = lineInputs,
        gstInvoice = src.invoice.gstInvoice,
        invoiceDiscountPaise = 0L,
        additionalChargesPaise = src.invoice.additionalChargesPaise,
        autoRoundOff = true,
        paidAtCreationPaise = 0L,
        paymentMode = "CASH",
        notes = "Converted from ${src.invoice.invoiceNumber}",
        godownId = src.invoice.godownId,
        sourceVoucherId = src.invoice.id,
        onCreated = onConverted,
      )
    }
  }

  fun recordPayment(
    party: PartyEntity,
    invoiceId: String?,
    direction: String,
    paymentMode: String,
    amountPaise: Long,
    referenceNo: String,
    notes: String,
    accountId: String = "",
    onDone: () -> Unit = {},
  ) {
    val biz = activeBusiness.value ?: return
    if (amountPaise <= 0L) {
      _snackbarMessage.value = "Enter a valid payment amount"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val payment =
        PaymentEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          partyId = party.id,
          partyName = party.name,
          invoiceId = invoiceId,
          direction = direction,
          paymentMode = paymentMode,
          amountPaise = amountPaise,
          paymentDateMs = now,
          referenceNo = referenceNo.trim().take(64),
          notes = notes.trim().take(300),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
          accountId = accountId,
        )
      dao.recordPaymentAtomically(payment)
      syncNow(silent = true)
      _snackbarMessage.value =
        if (direction == "IN") "Payment received recorded" else "Payment out recorded"
      onDone()
    }
  }

  fun recordMultiInvoicePayment(
    party: PartyEntity,
    direction: String,
    paymentMode: String,
    totalAmountPaise: Long,
    allocations: List<PaymentAllocationInput>,
    referenceNo: String,
    notes: String,
    accountId: String = "",
    onDone: () -> Unit = {},
  ) {
    val biz = activeBusiness.value ?: return
    if (totalAmountPaise <= 0L) {
      _snackbarMessage.value = "Enter a valid amount"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val allocStr = allocations.joinToString(";") { "${it.invoiceId}:${it.allocatedPaise}" }
      val payment =
        PaymentEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          partyId = party.id,
          partyName = party.name,
          invoiceId = allocations.firstOrNull()?.invoiceId,
          direction = direction,
          paymentMode = paymentMode,
          amountPaise = totalAmountPaise,
          paymentDateMs = now,
          referenceNo = referenceNo.trim().take(64),
          notes = notes.trim().take(300),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
          accountId = accountId,
          allocationsJson = allocStr,
        )
      dao.recordMultiInvoicePaymentAtomically(payment, allocations)
      syncNow(silent = true)
      _snackbarMessage.value = "Payment linked to ${allocations.size} bills"
      onDone()
    }
  }

  fun cancelInvoice(invoiceId: String) {
    viewModelScope.launch {
      dao.cancelInvoiceAtomically(invoiceId)
      syncNow(silent = true)
      _snackbarMessage.value = "Voucher cancelled and stock restored"
    }
  }

  fun moveToRecycleBin(invoiceId: String) {
    viewModelScope.launch {
      dao.moveInvoiceToRecycleBinAtomically(invoiceId)
      syncNow(silent = true)
      _snackbarMessage.value = "Moved to Recycle Bin"
    }
  }

  fun recoverFromRecycleBin(invoiceId: String) {
    viewModelScope.launch {
      dao.recoverInvoiceFromRecycleBinAtomically(invoiceId)
      syncNow(silent = true)
      _snackbarMessage.value = "Voucher restored from Recycle Bin"
    }
  }

  fun purgeFromRecycleBin(invoiceId: String) {
    viewModelScope.launch {
      dao.hardDeleteInvoice(invoiceId)
      _snackbarMessage.value = "Permanently deleted"
    }
  }

  fun saveCategory(name: String, categoryType: String) {
    val biz = activeBusiness.value ?: return
    val clean = name.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      dao.upsertCategory(
        CategoryEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          name = clean.take(60),
          categoryType = categoryType,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Category '$clean' added"
    }
  }

  fun saveGodown(name: String, address: String, isDefault: Boolean = false) {
    val biz = activeBusiness.value ?: return
    val clean = name.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      dao.upsertGodown(
        GodownEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          name = clean.take(80),
          address = address.trim().take(200),
          isDefault = isDefault,
        )
      )
      if (!biz.isGodownEnabled) {
        dao.upsertBusiness(biz.copy(isGodownEnabled = true, syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = System.currentTimeMillis()))
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Godown '$clean' saved"
    }
  }

  fun transferGodownStock(itemId: String, fromGodownId: String, toGodownId: String, qtyMilli: Long, remarks: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      dao.transferGodownStockAtomically(currentUserId, biz.id, itemId, fromGodownId, toGodownId, qtyMilli, remarks)
      syncNow(silent = true)
      _snackbarMessage.value = "Stock transferred between godowns"
    }
  }

  fun savePartyItemPrice(partyId: String, itemId: String, customPricePaise: Long) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      val existing = dao.getPartyItemPrice(partyId, itemId)
      dao.upsertPartyItemPrice(
        PartyItemPriceEntity(
          id = existing?.id ?: LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          partyId = partyId,
          itemId = itemId,
          customPricePaise = customPricePaise.coerceAtLeast(0L),
        )
      )
      _snackbarMessage.value = "Party-wise custom rate saved"
    }
  }

  fun saveBankAccount(
    accountType: String,
    aliasName: String,
    accountNoMasked: String,
    ifsc: String,
    bankName: String,
    branchName: String,
    upiId: String,
    openingBalancePaise: Long,
  ) {
    val biz = activeBusiness.value ?: return
    val clean = aliasName.trim()
    if (clean.isEmpty()) {
      _snackbarMessage.value = "Account name is required"
      return
    }
    viewModelScope.launch {
      dao.upsertBankAccount(
        BankAccountEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          accountType = accountType,
          aliasName = clean.take(80),
          accountNoMasked = accountNoMasked.trim().take(32),
          ifsc = ifsc.trim().uppercase().take(16),
          bankName = bankName.trim().take(120),
          branchName = branchName.trim().take(120),
          upiId = upiId.trim().take(100),
          openingBalancePaise = openingBalancePaise,
          currentBalancePaise = openingBalancePaise,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Account '$clean' added"
    }
  }

  fun recordCashBankTxn(
    accountId: String,
    counterAccountId: String,
    txnType: String,
    amountPaise: Long,
    notes: String,
  ) {
    val biz = activeBusiness.value ?: return
    if (amountPaise <= 0L) {
      _snackbarMessage.value = "Enter a valid amount"
      return
    }
    viewModelScope.launch {
      dao.recordCashBankTxnAtomically(
        CashBankTxnEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          accountId = accountId,
          counterAccountId = counterAccountId,
          txnType = txnType,
          amountPaise = amountPaise,
          notes = notes.trim().take(300),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Cash & Bank transaction recorded"
    }
  }

  fun saveExpense(
    categoryName: String,
    partyName: String,
    paymentMode: String,
    accountId: String,
    amountPaise: Long,
    gstRateBps: Int,
    notes: String,
  ) {
    val biz = activeBusiness.value ?: return
    if (amountPaise <= 0L) {
      _snackbarMessage.value = "Enter expense amount"
      return
    }
    viewModelScope.launch {
      val clampedBps = gstRateBps.coerceIn(0, 2800)
      val gstPaise =
        if (clampedBps > 0) (amountPaise * clampedBps) / (10000 + clampedBps)
        else 0L
      val num = "EXP-${(expenses.value.size + 1).toString().padStart(4, '0')}"
      dao.recordExpenseAtomically(
        ExpenseEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          expenseNumber = num,
          categoryName = categoryName.trim().ifBlank { "General Expense" }.take(80),
          partyName = partyName.trim().take(120),
          paymentMode = paymentMode,
          accountId = accountId,
          amountPaise = amountPaise,
          gstPaise = gstPaise,
          gstRateBps = clampedBps,
          notes = notes.trim().take(500),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Expense $num recorded"
    }
  }

  fun deleteExpense(exp: ExpenseEntity) {
    viewModelScope.launch {
      dao.upsertExpense(
        exp.copy(
          deleted = true,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Expense deleted"
    }
  }

  fun savePartyReminder(party: PartyEntity, title: String, notes: String, daysFromNow: Int) {
    val biz = activeBusiness.value ?: return
    if (title.isBlank()) return
    viewModelScope.launch {
      dao.upsertPartyReminder(
        PartyReminderEntity(
          id = LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          partyId = party.id,
          partyName = party.name,
          title = title.trim().take(120),
          notes = notes.trim().take(300),
          remindAtMs = System.currentTimeMillis() + daysFromNow.coerceAtLeast(0).toLong() * 86_400_000L,
        )
      )
      _snackbarMessage.value = "Follow-up reminder saved"
    }
  }

  fun toggleReminderCompleted(reminder: PartyReminderEntity) {
    viewModelScope.launch {
      dao.upsertPartyReminder(reminder.copy(completed = !reminder.completed))
    }
  }

  fun importDeviceContacts(entries: List<DeviceContactEntry>) {
    val biz = activeBusiness.value ?: return
    if (entries.isEmpty()) return
    viewModelScope.launch {
      val existingPhones = partiesWithBalance.value.map { it.party.phone }.toSet()
      var added = 0
      for (c in entries) {
        if (c.phone in existingPhones) continue
        dao.upsertParty(
          PartyEntity(
            id = LekhaDao.newId(),
            userId = currentUserId,
            businessId = biz.id,
            name = c.name.take(120),
            partyType = "CUSTOMER",
            phone = c.phone.take(20),
            stateCode = biz.stateCode,
            stateName = biz.stateName,
          )
        )
        added++
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Imported $added contacts as parties"
    }
  }

  fun importItemsCsv(csvText: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      val parsed = BackupAndImportManager.parseItemsCsv(csvText, currentUserId, biz.id)
      parsed.forEach { dao.upsertItem(it) }
      syncNow(silent = true)
      _snackbarMessage.value = "Imported ${parsed.size} items from CSV"
    }
  }

  fun importPartiesCsv(csvText: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      val parsed = BackupAndImportManager.parsePartiesCsv(csvText, currentUserId, biz.id, biz.stateCode)
      parsed.forEach { dao.upsertParty(it) }
      syncNow(silent = true)
      _snackbarMessage.value = "Imported ${parsed.size} parties from CSV"
    }
  }

  fun buildJsonBackup(): String {
    val biz = activeBusiness.value ?: return "{}"
    return BackupAndImportManager.buildFullBackupJson(
      business = biz,
      parties = partiesWithBalance.value.map { it.party },
      items = items.value,
      invoices = invoices.value,
      payments = payments.value,
      expenses = expenses.value,
      bankAccounts = bankAccounts.value,
      godowns = godowns.value,
      categories = categories.value,
    )
  }

  fun restoreFromJsonBackup(jsonText: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      BackupAndImportManager.restoreFullBackupJson(jsonText, currentUserId, biz, dao).fold(
        onSuccess = { sum ->
          syncNow(silent = true)
          _snackbarMessage.value =
            "Restored ${sum.partiesRestored} parties, ${sum.itemsRestored} items, ${sum.vouchersRestored} bills"
        },
        onFailure = { e -> _snackbarMessage.value = "Invalid backup JSON: ${e.message}" },
      )
    }
  }

  private fun buildLast7DaysBuckets(activeInvoices: List<InvoiceWithLines>): List<DailySalePoint> {
    val dayNames = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val points = mutableListOf<DailySalePoint>()
    for (offset in 6 downTo 0) {
      val cal = Calendar.getInstance()
      cal.add(Calendar.DAY_OF_YEAR, -offset)
      cal.set(Calendar.HOUR_OF_DAY, 0)
      cal.set(Calendar.MINUTE, 0)
      cal.set(Calendar.SECOND, 0)
      cal.set(Calendar.MILLISECOND, 0)
      val start = cal.timeInMillis
      val end = start + 86_400_000L
      val label = dayNames[cal.get(Calendar.DAY_OF_WEEK) - 1]
      val sum =
        activeInvoices
          .filter { it.invoice.invoiceDateMs in start until end }
          .sumOf { it.invoice.grandTotalPaise }
      points += DailySalePoint(label, sum)
    }
    return points
  }
}

private data class Quint<A, B, C, D, E>(
  val first: A,
  val second: B,
  val third: C,
  val fourth: D,
  val fifth: E,
)
