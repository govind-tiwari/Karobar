package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.LekhaDao
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SyncStatus
import com.example.data.local.UserPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.SyncSummary
import com.example.domain.GstCalculator
import com.example.domain.IndianStates
import com.example.domain.InvoiceLineInput
import java.util.Calendar
import kotlinx.coroutines.CancellationException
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
import org.json.JSONArray
import org.json.JSONObject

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
  val monthGstPaise: Long = 0L,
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

  val payments: StateFlow<List<PaymentEntity>> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(emptyList()) else dao.observePayments(currentUserId, bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val partiesWithBalance: StateFlow<List<PartyWithBalance>> =
    combine(rawParties, invoices, payments) { partyList, invList, payList ->
      val activeInvoices = invList.filter { it.invoice.status != "CANCELLED" }
      partyList.map { party ->
        val partyInvs = activeInvoices.filter { it.invoice.partyId == party.id }
        val billed = partyInvs.sumOf { it.invoice.grandTotalPaise }
        val partyPays = payList.filter { it.partyId == party.id }
        val paidIn = partyPays.filter { it.direction == "IN" }.sumOf { it.amountPaise }
        val paidOut = partyPays.filter { it.direction == "OUT" }.sumOf { it.amountPaise }
        val balance = party.openingBalancePaise + billed - paidIn + paidOut
        PartyWithBalance(
          party = party,
          balancePaise = balance,
          invoiceCount = partyInvs.size,
        )
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val dashboardMetrics: StateFlow<DashboardMetrics> =
    combine(businesses, partiesWithBalance, items, invoices, payments) {
      bizList,
      partyBalances,
      itemList,
      invList,
      payList ->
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
      val monthInvs = activeInvs.filter { it.invoice.invoiceDateMs >= monthStart }
      val monthSales = monthInvs.sumOf { it.invoice.grandTotalPaise }
      val monthGst =
        monthInvs.sumOf { it.invoice.cgstPaise + it.invoice.sgstPaise + it.invoice.igstPaise }

      val lowStock =
        itemList.count {
          it.itemType == "PRODUCT" && it.stockQtyMilli <= it.lowStockAlertMilli
        }

      val pendingCount =
        bizList.count { it.syncStatus != SyncStatus.SYNCED } +
          partyBalances.count { it.party.syncStatus != SyncStatus.SYNCED } +
          itemList.count { it.syncStatus != SyncStatus.SYNCED } +
          invList.count { it.invoice.syncStatus != SyncStatus.SYNCED } +
          payList.count { it.syncStatus != SyncStatus.SYNCED }

      val dailyBuckets = buildLast7DaysBuckets(activeInvs)

      DashboardMetrics(
        toCollectPaise = toCollect,
        toPayPaise = toPay,
        monthSalesPaise = monthSales,
        monthGstPaise = monthGst,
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
      val id = existingId ?: LekhaDao.newId()
      val entity =
        BusinessEntity(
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
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      dao.upsertBusiness(entity)
      prefs.setActiveBusinessId(currentUserId, id)
      syncNow(silent = true)
      _snackbarMessage.value = if (existingId == null) "Business created" else "Business updated"
      onDone()
    }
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
      val party =
        PartyEntity(
          id = existingId ?: LekhaDao.newId(),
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
    onDone: (ItemEntity) -> Unit = {},
  ) {
    val biz = activeBusiness.value ?: return
    val cleanName = name.trim()
    if (cleanName.isEmpty()) {
      _snackbarMessage.value = "Item name is required"
      return
    }
    viewModelScope.launch {
      val item =
        ItemEntity(
          id = existingId ?: LekhaDao.newId(),
          userId = currentUserId,
          businessId = biz.id,
          name = cleanName.take(120),
          itemType = itemType,
          sku = sku.trim().take(40),
          hsnSac = hsnSac.trim().take(12),
          unit = unit.trim().ifBlank { "PCS" }.take(20),
          salePricePaise = salePricePaise.coerceAtLeast(0L),
          purchasePricePaise = purchasePricePaise.coerceAtLeast(0L),
          taxRateBps = taxRateBps.coerceIn(0, 2800),
          taxInclusive = taxInclusive,
          stockQtyMilli = stockQtyMilli,
          lowStockAlertMilli = lowStockAlertMilli.coerceAtLeast(0L),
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

  fun adjustItemStock(item: ItemEntity, deltaMilli: Long) {
    viewModelScope.launch {
      dao.upsertItem(
        item.copy(
          stockQtyMilli = (item.stockQtyMilli + deltaMilli).coerceAtLeast(0L),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Stock updated for ${item.name}"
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
    val biz = activeBusiness.value ?: return
    if (lines.isEmpty()) {
      _snackbarMessage.value = "Add at least one item to create a bill"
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
        )
      val clampedPaid = paidAtCreationPaise.coerceIn(0L, calc.grandTotalPaise)
      val status =
        when {
          calc.grandTotalPaise == 0L || clampedPaid >= calc.grandTotalPaise -> "PAID"
          clampedPaid > 0L -> "PARTIAL"
          else -> "UNPAID"
        }
      val seq = biz.nextInvoiceNumber.coerceAtLeast(1L)
      val invNumber = "${biz.invoicePrefix}${seq.toString().padStart(4, '0')}"
      val invId = LekhaDao.newId()
      val now = System.currentTimeMillis()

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
          dueDateMs = now + 15L * 86_400_000L,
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
          )
        }

      val upfrontPayment =
        if (clampedPaid > 0L) {
          PaymentEntity(
            id = LekhaDao.newId(),
            userId = currentUserId,
            businessId = biz.id,
            partyId = party.id,
            partyName = party.name,
            invoiceId = invId,
            direction = "IN",
            paymentMode = paymentMode,
            amountPaise = clampedPaid,
            paymentDateMs = now,
            referenceNo = "",
            notes = "Payment on $invNumber",
            deleted = false,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        } else null

      dao.createInvoiceAtomically(invEntity, lineEntities, upfrontPayment)
      syncNow(silent = true)
      _snackbarMessage.value = "Invoice $invNumber saved"
      onCreated(invId)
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
        )
      dao.recordPaymentAtomically(payment)
      syncNow(silent = true)
      _snackbarMessage.value =
        if (direction == "IN") "Payment received recorded" else "Payment out recorded"
      onDone()
    }
  }

  fun cancelInvoice(invoiceId: String) {
    viewModelScope.launch {
      dao.cancelInvoiceAtomically(invoiceId)
      syncNow(silent = true)
      _snackbarMessage.value = "Invoice cancelled and stock restored"
    }
  }

  fun buildJsonBackup(): String {
    val biz = activeBusiness.value
    val root = JSONObject()
    root.put("exportedAtMs", System.currentTimeMillis())
    root.put("business", biz?.legalName ?: "")
    root.put("gstin", biz?.gstin ?: "")
    root.put(
      "parties",
      JSONArray(
        partiesWithBalance.value.map { p ->
          JSONObject().apply {
            put("name", p.party.name)
            put("type", p.party.partyType)
            put("gstin", p.party.gstin)
            put("balancePaise", p.balancePaise)
          }
        }
      ),
    )
    root.put(
      "items",
      JSONArray(
        items.value.map { item ->
          JSONObject().apply {
            put("name", item.name)
            put("hsnSac", item.hsnSac)
            put("salePricePaise", item.salePricePaise)
            put("taxRateBps", item.taxRateBps)
            put("stockQtyMilli", item.stockQtyMilli)
          }
        }
      ),
    )
    root.put(
      "invoices",
      JSONArray(
        invoices.value.map { inv ->
          JSONObject().apply {
            put("invoiceNumber", inv.invoice.invoiceNumber)
            put("partyName", inv.invoice.partyName)
            put("status", inv.invoice.status)
            put("grandTotalPaise", inv.invoice.grandTotalPaise)
            put("paidPaise", inv.invoice.paidPaise)
          }
        }
      ),
    )
    return root.toString(2)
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
