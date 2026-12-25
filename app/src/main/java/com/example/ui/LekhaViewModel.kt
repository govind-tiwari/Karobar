package com.example.ui

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.billing.CashfreeBillingClient
import com.example.billing.CashfreeCheckoutBridge
import com.example.billing.CashfreeCheckoutStatus
import com.example.data.local.AuditLogEntity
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
import com.example.data.local.ItemBatchEntity
import com.example.data.local.ItemSerialEntity
import com.example.data.local.JoinedBusinessEntity
import com.example.data.local.LekhaDao
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.data.local.PartyReminderEntity
import com.example.data.local.PaymentAllocationInput
import com.example.data.local.PaymentEntity
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StaffSalaryPaymentEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.PartyAddressEntity
import com.example.data.local.ItemVariantEntity
import com.example.data.local.ExpenseLineEntity
import com.example.data.local.SyncStatus
import com.example.data.local.UserPreferences
import com.example.data.local.VoucherSequenceEntity
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.FreePublicApis
import com.example.data.remote.GstinLookupResult
import com.example.data.remote.SyncSummary
import com.example.domain.BackupAndImportManager
import com.example.domain.BankStatementRow
import com.example.domain.BusinessConfigCodec
import com.example.domain.GstCalculator
import com.example.domain.IndianStates
import com.example.domain.InvoiceLineInput
import com.example.domain.PinSecurityHelper
import com.example.domain.RecurringLineSpec
import com.example.domain.RecurringScheduleHelper
import com.example.domain.ReportsAndComplianceEngine
import com.example.domain.StaffRole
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

  private val _businessesLoaded = MutableStateFlow(false)
  val businessesLoaded: StateFlow<Boolean> = _businessesLoaded.asStateFlow()

  private val _initialCloudSyncDone = MutableStateFlow(false)
  val initialCloudSyncDone: StateFlow<Boolean> = _initialCloudSyncDone.asStateFlow()

  private val _initialCloudSyncError = MutableStateFlow<String?>(null)
  val initialCloudSyncError: StateFlow<String?> = _initialCloudSyncError.asStateFlow()

  fun skipInitialCloudRestore() {
    _initialCloudSyncDone.value = true
  }

  val businesses: StateFlow<List<BusinessEntity>> =
    dao.observeAccessibleBusinesses(currentUserId)
      .onEach { _businessesLoaded.value = true }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val joinedBusinesses: StateFlow<List<JoinedBusinessEntity>> =
    dao.observeJoinedBusinesses(currentUserId)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val activeBusiness: StateFlow<BusinessEntity?> =
    combine(businesses, prefs.activeBusinessId(currentUserId)) { list, savedId ->
      list.firstOrNull { it.id == savedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val activeJoinedBusiness: StateFlow<JoinedBusinessEntity?> =
    combine(activeBusiness, joinedBusinesses) { biz, joined ->
      if (biz == null || biz.userId == currentUserId) null
      else joined.firstOrNull { it.businessId == biz.id && it.active }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val isJoinedStaffDevice: StateFlow<Boolean> =
    activeBusiness
      .map { biz -> biz != null && biz.userId != currentUserId }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

  val lastSyncMs: StateFlow<Long> =
    prefs.lastSyncMs(currentUserId)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

  private val activeBusinessIdFlow: Flow<String?> = activeBusiness.map { it?.id }
  private val activeBusinessScopeFlow: Flow<Pair<String, String>?> =
    activeBusiness.map { biz -> biz?.let { it.userId to it.id } }

  private val rawParties: StateFlow<List<PartyEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeParties(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val items: StateFlow<List<ItemEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeItems(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val invoices: StateFlow<List<InvoiceWithLines>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeInvoices(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val deletedInvoices: StateFlow<List<InvoiceWithLines>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeDeletedInvoices(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val payments: StateFlow<List<PaymentEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observePayments(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val categories: StateFlow<List<CategoryEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeCategories(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val godowns: StateFlow<List<GodownEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeGodowns(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val itemGodownStocks: StateFlow<List<ItemGodownStockEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeItemGodownStocks(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val stockMovements: StateFlow<List<StockMovementEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeStockMovements(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val itemSerials: StateFlow<List<ItemSerialEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeItemSerials(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val partyItemPrices: StateFlow<List<PartyItemPriceEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observePartyItemPrices(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val bankAccounts: StateFlow<List<BankAccountEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeBankAccounts(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val cashBankTxns: StateFlow<List<CashBankTxnEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeCashBankTxns(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val expenses: StateFlow<List<ExpenseEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeExpenses(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val partyReminders: StateFlow<List<PartyReminderEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observePartyReminders(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val recurringTemplates: StateFlow<List<RecurringTemplateEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeRecurringTemplates(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val staffMembers: StateFlow<List<StaffMemberEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeStaffMembers(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val auditLogs: StateFlow<List<AuditLogEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeAuditLogs(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val staffAttendance: StateFlow<List<StaffAttendanceEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeStaffAttendance(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val staffSalaryPayments: StateFlow<List<StaffSalaryPaymentEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeStaffSalaryPayments(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val partyAddresses: StateFlow<List<PartyAddressEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observePartyAddresses(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val itemVariants: StateFlow<List<ItemVariantEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeItemVariants(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val itemBatches: StateFlow<List<ItemBatchEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeItemBatches(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val appLanguageState: StateFlow<String> =
    prefs.appLanguage.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "en")

  private fun tr(en: String, hi: String, gu: String, hig: String): String =
    when (appLanguageState.value) {
      "hi" -> hi
      "gu" -> gu
      "hig" -> hig
      else -> en
    }

  fun lookupGstin(gstin: String, onResult: (Result<GstinLookupResult>) -> Unit) {
    viewModelScope.launch {
      val res = FreePublicApis.lookupGstin(gstin, forceRefresh = false)
      res.onFailure { err ->
        _snackbarMessage.value = err.message ?: tr("GSTIN lookup failed", "GSTIN सत्यापन विफल", "GSTIN ચકાસણી નિષ્ફળ", "GSTIN verify fail hua")
      }
      onResult(res)
    }
  }

  val expenseLines: StateFlow<List<ExpenseLineEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeExpenseLines(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val voucherSequences: StateFlow<List<VoucherSequenceEntity>> =
    activeBusinessScopeFlow
      .flatMapLatest { scope ->
        if (scope == null) flowOf(emptyList()) else dao.observeVoucherSequences(scope.first, scope.second)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val overdueAlertsEnabled: StateFlow<Boolean> =
    prefs.overdueAlertsEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

  val dailySummaryEnabled: StateFlow<Boolean> =
    prefs.dailySummaryEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

  val staffReminderEnabled: StateFlow<Boolean> =
    prefs.staffReminderEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

  val showHsnOnInvoice: StateFlow<Boolean> =
    prefs.showHsnOnInvoice.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

  val showBankOnInvoice: StateFlow<Boolean> =
    prefs.showBankOnInvoice.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

  val showSignatureOnInvoice: StateFlow<Boolean> =
    prefs.showSignatureOnInvoice.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

  val showFreeQtyColumn: StateFlow<Boolean> =
    prefs.showFreeQtyColumn.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

  private val cashfreeClient = CashfreeBillingClient()
  val isCashfreeConfigured: Boolean
    get() = cashfreeClient.isConfigured

  private val _cashfreeCheckoutStatus = MutableStateFlow<CashfreeCheckoutStatus>(CashfreeCheckoutStatus.Idle)
  val cashfreeCheckoutStatus: StateFlow<CashfreeCheckoutStatus> = _cashfreeCheckoutStatus.asStateFlow()

  val lastReceiptPhone: StateFlow<String> =
    prefs.lastReceiptPhone.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

  private var lastCashfreeOrderId: String? = null

  val entitlementState: StateFlow<com.example.domain.EntitlementState> =
    prefs.entitlementState.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000L),
      com.example.domain.EntitlementState(
        billingEnforcementEnabled = com.example.domain.KarobarBillingConfig.DEFAULT_ENFORCEMENT_ENABLED,
      ),
    )

  /**
   * Read-only owner plan tier badge inherited by staff inside a remote joined business.
   * Reads ONLY `users/{ownerUid}/businesses/{businessId}/meta/planBadge` (zero billing/payment details).
   */
  val staffInheritedPlanTier: StateFlow<com.example.domain.PlanTier?> =
    activeBusiness
      .flatMapLatest { biz ->
        if (biz == null || biz.userId == currentUserId) {
          flowOf(null)
        } else {
          syncRepo.observeBusinessPlanBadge(biz.userId, biz.id)
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val inboxNotifications: StateFlow<List<com.example.data.remote.FirestoreSyncRepository.InboxNotification>> =
    syncRepo.observeInboxNotifications(currentUserId)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  fun markNotificationRead(notifId: String) {
    viewModelScope.launch { syncRepo.markNotificationRead(currentUserId, notifId) }
  }

  fun deleteInboxNotification(notifId: String) {
    viewModelScope.launch { syncRepo.deleteInboxNotification(currentUserId, notifId) }
  }

  fun sendTeamNotification(
    target: String = "OWNER",
    title: String,
    body: String,
    route: String = "dashboard",
    type: String = "TEAM_EVENT",
  ) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      cashfreeClient.sendEventNotification(
        ownerUid = biz.userId,
        businessId = biz.id,
        target = target,
        title = title,
        body = body,
        route = route,
        type = type,
      )
    }
  }

  private fun nextSequentialDocNumber(prefix: String, existingNumbers: Iterable<String>): String {
    val regex = Regex("^${Regex.escape(prefix)}-(\\d+)$", RegexOption.IGNORE_CASE)
    val maxNum = existingNumbers.mapNotNull { raw ->
      regex.matchEntire(raw.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
    }.maxOrNull() ?: 0
    return "$prefix-${(maxNum + 1).toString().padStart(4, '0')}"
  }

  private fun computeExpenseLineAmountPaise(qtyMilli: Long, ratePaise: Long): Long {
    if (qtyMilli <= 0L || ratePaise <= 0L) return 0L
    return java.math.BigDecimal.valueOf(qtyMilli)
      .multiply(java.math.BigDecimal.valueOf(ratePaise))
      .divide(java.math.BigDecimal.valueOf(1000L), 0, java.math.RoundingMode.HALF_UP)
      .toLong()
  }

  private fun computeInclusiveGstPaise(totalPaise: Long, rateBps: Int): Long {
    if (totalPaise <= 0L || rateBps <= 0) return 0L
    return java.math.BigDecimal.valueOf(totalPaise)
      .multiply(java.math.BigDecimal.valueOf(rateBps.toLong()))
      .divide(java.math.BigDecimal.valueOf(10000L + rateBps.toLong()), 0, java.math.RoundingMode.HALF_UP)
      .toLong()
  }

  fun startFreeTrial() {
    viewModelScope.launch {
      val current = entitlementState.value
      if (current.trialUsed) {
        _snackbarMessage.value = "14-day free trial has already been used on this account."
        return@launch
      }
      if (!cashfreeClient.isConfigured) {
        _snackbarMessage.value = "Trial server is not configured yet. Please try again later."
        return@launch
      }
      cashfreeClient.startServerTrial().fold(
        onSuccess = { res ->
          // Pull authoritative server entitlement into local cache
          syncRepo.fetchEntitlement(currentUserId).getOrNull()?.let { remote ->
            prefs.applyRemoteEntitlement(remote)
          } ?: run {
            if (res.trialEndsAtMs > 0L) prefs.startLocalTrial(res.trialEndsAtMs)
          }
          _snackbarMessage.value =
            if (res.alreadyUsed) "14-day free trial has already been used on this account."
            else "14-day Karobar Plus free trial activated — no card or autopay!"
        },
        onFailure = { err ->
          _snackbarMessage.value =
            err.message ?: "Connect to the internet to start your 14-day free trial."
        },
      )
    }
  }

  fun startCashfreeCheckout(
    activity: ComponentActivity,
    tier: com.example.domain.PlanTier,
    cycle: com.example.domain.BillingCycle,
    customerPhone: String,
    customerEmail: String,
    customerName: String,
  ) {
    viewModelScope.launch {
      val digits = customerPhone.filter { it.isDigit() }.let {
        if (it.length == 12 && it.startsWith("91")) it.drop(2) else it
      }
      if (digits.length != 10) {
        _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Failed(
          orderId = null,
          message = "Enter a valid 10-digit mobile number for your payment receipt.",
        )
        return@launch
      }
      prefs.setLastReceiptPhone(digits)
      _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.CreatingOrder(tier, cycle)
      val orderResult = cashfreeClient.createOrder(
        tier = tier,
        cycle = cycle,
        customerPhone = digits,
        customerEmail = customerEmail.trim(),
        customerName = customerName.trim(),
      )
      orderResult.fold(
        onSuccess = { session ->
          lastCashfreeOrderId = session.orderId
          prefs.setLastCashfreeOrderId(session.orderId)
          _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.OpeningCheckout(session.orderId, tier, cycle)
          cashfreeClient.launchCheckout(activity, session)
            .onFailure { launchErr ->
              _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Failed(
                orderId = session.orderId,
                message = launchErr.message ?: "Unable to open Cashfree checkout.",
              )
            }
        },
        onFailure = { err ->
          _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Failed(
            orderId = null,
            message = err.message ?: "Could not start payment. Please try again.",
          )
        },
      )
    }
  }

  private fun verifyCashfreeOrderOnServer(orderId: String) {
    lastCashfreeOrderId = orderId
    viewModelScope.launch {
      prefs.setLastCashfreeOrderId(orderId)
      _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Verifying(orderId)
      cashfreeClient.verifyOrder(orderId).fold(
        onSuccess = { res ->
          // Always sync authoritative entitlement document from Firestore.
          syncRepo.fetchEntitlement(currentUserId).getOrNull()?.let { remote ->
            prefs.applyRemoteEntitlement(remote)
          }
          // NEVER report Activated unless server explicitly fulfilled the order!
          if (res.fulfilled) {
            prefs.setLastCashfreeOrderId(null)
            lastCashfreeOrderId = null
            val tier = com.example.domain.PlanTier.fromCode(res.planTier).takeIf { it != com.example.domain.PlanTier.FREE }
              ?: entitlementState.value.effectiveTier()
            _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Activated(
              orderId = res.orderId,
              planTier = tier,
              expiresAtMs = res.expiresAtMs,
            )
            _snackbarMessage.value = "${tier.displayName} activated automatically!"
          } else {
            val detail = when {
              res.orderStatus.equals("PAID", ignoreCase = true) ->
                "Payment received and is under verification. Contact support with Order ID ${res.orderId} if it doesn't activate within a few minutes."
              else ->
                "Payment status: ${res.orderStatus}. Your plan activates automatically once confirmed by your bank."
            }
            _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Pending(
              orderId = res.orderId,
              message = detail,
            )
          }
        },
        onFailure = { err ->
          _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Pending(
            orderId = orderId,
            message = err.message ?: "Confirming payment in background. Your plan will unlock automatically.",
          )
        },
      )
    }
  }

  fun recheckPendingCashfreeOrder() {
    viewModelScope.launch {
      val oid = lastCashfreeOrderId ?: prefs.lastCashfreeOrderId.first()
      if (!oid.isNullOrBlank()) {
        verifyCashfreeOrderOnServer(oid)
      } else {
        refreshPlanStatus()
      }
    }
  }

  fun resetCashfreeCheckoutStatus() {
    _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Idle
  }

  fun failCashfreeCheckout(message: String) {
    _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Failed(
      orderId = lastCashfreeOrderId,
      message = message.ifBlank { "Unable to start payment. Please try again." },
    )
  }

  fun refreshPlanStatus() {
    viewModelScope.launch {
      syncRepo.fetchEntitlement(currentUserId)
        .onSuccess { remote ->
          if (remote != null) {
            prefs.applyRemoteEntitlement(remote)
            _snackbarMessage.value = "Plan status updated: ${remote.effectiveTier().displayName}"
          } else {
            _snackbarMessage.value = "Current plan: ${entitlementState.value.effectiveTier().displayName}"
          }
        }
        .onFailure {
          _snackbarMessage.value = "Unable to refresh plan status. Check your internet connection."
        }
    }
  }

  fun onBillShared(onTriggerTrialNudge: () -> Unit) {
    viewModelScope.launch {
      if (entitlementState.value.effectiveTier() == com.example.domain.PlanTier.FREE &&
        prefs.incrementSharedBillAndCheckNudge()
      ) {
        onTriggerTrialNudge()
      }
    }
  }

  val appPinLockEnabled: StateFlow<Boolean> =
    prefs.appPinLockEnabled
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

  val activeStaffId: StateFlow<String?> =
    activeBusinessIdFlow
      .flatMapLatest { bizId ->
        if (bizId == null) flowOf(null) else prefs.activeStaffId(bizId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val activeStaffMember: StateFlow<StaffMemberEntity?> =
    combine(staffMembers, activeStaffId, activeJoinedBusiness) { list, id, joined ->
      if (joined != null) {
        list.firstOrNull { it.id == joined.staffId }
          ?: StaffMemberEntity(
            id = joined.staffId,
            userId = joined.ownerUid,
            businessId = joined.businessId,
            name = joined.staffName,
            role = joined.role,
            active = joined.active,
            linkedUid = currentUserId,
            inviteCode = joined.inviteCode,
          )
      } else if (id.isNullOrBlank()) null
      else list.firstOrNull { it.id == id && it.active }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val activeStaffRole: StateFlow<StaffRole> =
    combine(activeJoinedBusiness, activeStaffMember) { joined, staff ->
      if (joined != null) StaffRole.fromCode(joined.role)
      else StaffRole.fromCode(staff?.role)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StaffRole.ADMIN)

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
        // Only CLEARED cheques/payments affect party outstanding balance (P-F01)
        val partyPays = payList.filter { it.partyId == party.id && it.chequeStatus == "CLEARED" }
        val paidIn = partyPays.filter { it.direction == "IN" }.sumOf { it.amountPaise + it.discountPaise }
        val paidOut = partyPays.filter { it.direction == "OUT" }.sumOf { it.amountPaise + it.discountPaise }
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
    viewModelScope.launch {
      val cachedJson = prefs.cachedFxRatesJson.first()
      if (cachedJson.isNotBlank()) {
        runCatching {
          val obj = JSONObject(cachedJson)
          val restored = mutableMapOf<String, Double>()
          obj.keys().forEach { k -> restored[k] = obj.optDouble(k, 1.0) }
          if (restored.isNotEmpty()) _fxRates.value = restored
        }
      }
    }
    viewModelScope.launch {
      lastCashfreeOrderId = prefs.lastCashfreeOrderId.first()
    }
    CashfreeCheckoutBridge.attach(
      onVerifyOrder = { orderId -> verifyCashfreeOrderOnServer(orderId) },
      onFailureOrder = { orderId, message ->
        _cashfreeCheckoutStatus.value = CashfreeCheckoutStatus.Failed(orderId, message)
      },
    )
    viewModelScope.launch {
      syncRepo.observeEntitlement(currentUserId).collect { remote ->
        if (remote != null) {
          prefs.applyRemoteEntitlement(remote)
        }
      }
    }
    syncNow(silent = true)
  }

  override fun onCleared() {
    CashfreeCheckoutBridge.detach()
    super.onCleared()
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
      syncRepo.fetchEntitlement(currentUserId).getOrNull()?.let { remote ->
        prefs.applyRemoteEntitlement(remote)
      }
      val ent = prefs.entitlementState.first()
      if (silent && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.AUTO_CLOUD_SYNC, ent)) {
        _syncState.value = SyncUiState.Idle
        _initialCloudSyncDone.value = true
        return@launch
      }
      val result = syncRepo.syncBidirectional(currentUserId)
      result.fold(
        onSuccess = { summary ->
          prefs.setLastSyncMs(currentUserId, summary.syncedAtMs)
          _syncState.value = SyncUiState.Synced(summary)
          _initialCloudSyncError.value = null
          _initialCloudSyncDone.value = true
          if (!silent) {
            val conflictNote = if (summary.conflictCount > 0) ", ${summary.conflictCount} resolved" else ""
            _snackbarMessage.value =
              "Cloud sync complete (${summary.pushedCount} uploaded, ${summary.pulledCount} restored$conflictNote)"
          }
        },
        onFailure = { error ->
          Log.w("LekhaVM", "Sync deferred (offline or unavailable): ${error.message}")
          val msg = error.localizedMessage ?: "Saved offline; sync pending"
          _syncState.value = SyncUiState.OfflineOrError(msg)
          if (!_initialCloudSyncDone.value) {
            _initialCloudSyncError.value = msg
            _initialCloudSyncDone.value = true
          }
          if (!silent) {
            _snackbarMessage.value = "Saved offline. Will sync when connected."
          }
        },
      )
    }
  }

  /**
   * Owner-only permanent business deletion. Deletes all Firestore subcollections + business doc
   * (enforced server-side by `firestore.rules`) and atomically clears all 25 child tables in Room.
   */
  fun deleteBusiness(businessId: String, onComplete: (Result<Unit>) -> Unit = {}) {
    viewModelScope.launch {
      val biz = dao.getBusinessById(businessId)
      if (biz == null) {
        val err = IllegalArgumentException("Business not found.")
        _snackbarMessage.value = err.message
        onComplete(Result.failure(err))
        return@launch
      }
      if (biz.userId != currentUserId) {
        val err = SecurityException("Only the business owner can permanently delete this business.")
        _snackbarMessage.value = err.message
        onComplete(Result.failure(err))
        return@launch
      }
      val cloudRes = syncRepo.deleteBusinessPermanently(currentUserId, businessId)
      if (cloudRes.isFailure) {
        val err = cloudRes.exceptionOrNull() ?: IllegalStateException("Cloud delete failed")
        _snackbarMessage.value = "Unable to delete from cloud: ${err.message}. Check internet and retry."
        onComplete(Result.failure(err))
        return@launch
      }
      try {
        dao.deleteBusinessPermanentlyAtomically(businessId)
        val remaining = dao.observeAccessibleBusinesses(currentUserId).first()
        val nextId = remaining.firstOrNull()?.id.orEmpty()
        if (nextId.isNotBlank()) {
          prefs.setActiveBusinessId(currentUserId, nextId)
          syncRepo.ensureUserProfile(currentUserId, nextId)
        }
        _snackbarMessage.value = "${biz.legalName} permanently deleted."
        onComplete(Result.success(Unit))
      } catch (e: Exception) {
        _snackbarMessage.value = "Local delete failed: ${e.message}"
        onComplete(Result.failure(e))
      }
    }
  }

  fun refreshFxRates() {
    viewModelScope.launch {
      FreePublicApis.fetchInrRates().fold(
        onSuccess = { map ->
          _fxRates.value = map
          val obj = JSONObject()
          map.forEach { (k, v) -> obj.put(k, v) }
          prefs.setCachedFxRatesJson(obj.toString())
          _snackbarMessage.value = "Exchange rates updated & cached (${map.size} currencies)"
        },
        onFailure = { _snackbarMessage.value = "Using cached offline FX rates" },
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
    referredByCode: String = "",
    allowNegativeStock: Boolean = false,
    initialStarterTemplates: List<com.example.domain.StarterProductTemplate> = emptyList(),
    businessType: String = "",
    logoPath: String = "",
    signaturePath: String = "",
    typedSignatureText: String? = null,
    typedSignatureStyle: String? = null,
    typedSignatureColorHex: String? = null,
    signatureMode: String? = null,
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
    val state = IndianStates.findByCode(stateCode)
      ?: IndianStates.findByCode("27")
      ?: IndianStates.all.first()
    viewModelScope.launch {
      val existing = existingId?.let { dao.getBusinessById(it) }
      val ownerUid = existing?.userId ?: currentUserId
      val id = existingId ?: LekhaDao.newId()
      val now = System.currentTimeMillis()
      val refCode =
        existing?.referralCode?.takeIf { it.isNotBlank() }
          ?: "KB-${id.replace("-", "").take(6).uppercase()}"
      val parsedCfg = BusinessConfigCodec.parseCustomConfig(existing?.customFieldsConfigJson.orEmpty())
      val updatedCfgJson =
        if (businessType.isNotBlank()) {
          BusinessConfigCodec.encodeCustomConfig(parsedCfg.copy(businessType = businessType.trim()))
        } else {
          existing?.customFieldsConfigJson.orEmpty()
        }
      val updatedInvoiceSettingsJson =
        if (signatureMode != null || typedSignatureText != null) {
          val curInv = BusinessConfigCodec.parseInvoiceConfig(existing?.invoiceSettingsJson.orEmpty())
          val modeVal = signatureMode ?: if (signaturePath.isNotBlank()) "IMAGE" else if (!typedSignatureText.isNullOrBlank()) "TYPED" else curInv.signatureMode
          BusinessConfigCodec.encodeInvoiceConfig(
            curInv.copy(
              signatureMode = modeVal,
              typedSignatureText = typedSignatureText ?: curInv.typedSignatureText,
              typedSignatureStyle = typedSignatureStyle ?: curInv.typedSignatureStyle,
              typedSignatureColorHex = typedSignatureColorHex ?: curInv.typedSignatureColorHex,
            )
          )
        } else {
          existing?.invoiceSettingsJson.orEmpty()
        }
      val entity =
        (existing ?: BusinessEntity(id = id, userId = ownerUid, legalName = cleanName)).copy(
          id = id,
          userId = ownerUid,
          legalName = cleanName.take(120),
          tradeName = tradeName.trim().take(120),
          phone = phone.trim().take(20),
          email = email.trim().take(120),
          gstin = cleanGstin,
          gstRegistered = gstRegistered || cleanGstin.isNotEmpty(),
          stateCode = state.code,
          stateName = state.name,
          address = address.trim().take(300),
          invoicePrefix = invoicePrefix.trim().ifBlank { "INV-" }.take(16),
          nextInvoiceNumber = nextInvoiceNumber.coerceAtLeast(1L),
          upiId = upiId.trim().take(100),
          termsAndConditions = terms.trim().take(500),
          allowNegativeStock = existing?.allowNegativeStock ?: allowNegativeStock,
          referralCode = refCode,
          referredByCode = referredByCode.trim().uppercase().take(24).ifBlank { existing?.referredByCode ?: "" },
          logoPath = logoPath.ifBlank { existing?.logoPath.orEmpty() },
          signaturePath = signaturePath.ifBlank { existing?.signaturePath.orEmpty() },
          customFieldsConfigJson = updatedCfgJson,
          invoiceSettingsJson = updatedInvoiceSettingsJson,
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      dao.upsertBusiness(entity)
      if (existing == null) {
        dao.upsertBankAccount(
          BankAccountEntity(
            id = LekhaDao.newId(),
            userId = ownerUid,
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
            userId = ownerUid,
            businessId = id,
            name = "Main Godown",
            isDefault = true,
            clientUpdatedAtMs = now,
          )
        )
        for (t in initialStarterTemplates) {
          dao.upsertItem(
            ItemEntity(
              id = LekhaDao.newId(),
              userId = ownerUid,
              businessId = id,
              name = t.name,
              itemType = if (t.isService) "SERVICE" else "PRODUCT",
              hsnSac = t.hsnSac,
              unit = t.unit,
              salePricePaise = t.salePricePaise,
              purchasePricePaise = t.purchasePricePaise,
              taxRateBps = t.taxRateBps,
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
        }
      }
      prefs.setActiveBusinessId(currentUserId, id)
      recordAuditInternal(id, if (existingId == null) "CREATE_BUSINESS" else "UPDATE_BUSINESS", "Business", id, cleanName)
      syncNow(silent = true)
      val cleanRefCode = referredByCode.trim().uppercase().take(24)
      if (cashfreeClient.isConfigured && (refCode.isNotBlank() || cleanRefCode.isNotBlank())) {
        cashfreeClient.registerReferral(
          myCode = refCode,
          referredByCode = cleanRefCode,
        ).onSuccess { res ->
          if (!res.ok && res.message.isNotBlank()) {
            _snackbarMessage.value = res.message
          }
        }
      }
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
    allowNegativeStock: Boolean? = null,
    referredByCode: String? = null,
  ) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      val updatedInvoiceJson =
        if (!signaturePath.isNullOrBlank()) {
          val curInv = BusinessConfigCodec.parseInvoiceConfig(biz.invoiceSettingsJson)
          BusinessConfigCodec.encodeInvoiceConfig(curInv.copy(signatureMode = "IMAGE"))
        } else {
          biz.invoiceSettingsJson
        }
      dao.upsertBusiness(
        biz.copy(
          logoPath = logoPath ?: biz.logoPath,
          signaturePath = signaturePath ?: biz.signaturePath,
          invoiceSettingsJson = updatedInvoiceJson,
          selectedThemeId = selectedThemeId ?: biz.selectedThemeId,
          themeColorHex = themeColorHex ?: biz.themeColorHex,
          isGodownEnabled = isGodownEnabled ?: biz.isGodownEnabled,
          loyaltyEnabled = loyaltyEnabled ?: biz.loyaltyEnabled,
          loyaltyPointsPer100Rs = loyaltyPointsPer100Rs ?: biz.loyaltyPointsPer100Rs,
          fyStartMonth = fyStartMonth ?: biz.fyStartMonth,
          gstRegType = gstRegType ?: biz.gstRegType,
          allowNegativeStock = allowNegativeStock ?: biz.allowNegativeStock,
          referredByCode = referredByCode?.trim()?.uppercase()?.take(24) ?: biz.referredByCode,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      if (cashfreeClient.isConfigured && referredByCode != null && referredByCode.isNotBlank()) {
        val cleanRef = referredByCode.trim().uppercase().take(24)
        cashfreeClient.registerReferral(myCode = biz.referralCode.ifBlank { "KB-${biz.id.replace("-", "").take(6).uppercase()}" }, referredByCode = cleanRef)
          .onSuccess { res ->
            if (!res.ok && res.message.isNotBlank()) {
              _snackbarMessage.value = res.message
            }
          }
      }
      _snackbarMessage.value = "Business preferences updated"
    }
  }

  fun setBusinessPinLock(pin: String) {
    val biz = activeBusiness.value ?: return
    val clean = pin.trim()
    if (clean.length < 4) {
      _snackbarMessage.value = "Enter at least a 4-digit PIN"
      return
    }
    viewModelScope.launch {
      val hash = PinSecurityHelper.hashPin(clean)
      dao.upsertBusiness(
        biz.copy(
          pinHash = hash,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      prefs.setAppPinLockEnabled(true)
      recordAuditInternal(biz.id, "SET_PIN_LOCK", "Business", biz.id, "App PIN lock enabled")
      syncNow(silent = true)
      _snackbarMessage.value = "App PIN lock enabled"
    }
  }

  fun disableBusinessPinLock() {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      dao.upsertBusiness(
        biz.copy(
          pinHash = "",
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      prefs.setAppPinLockEnabled(false)
      recordAuditInternal(biz.id, "DISABLE_PIN_LOCK", "Business", biz.id, "App PIN lock disabled")
      syncNow(silent = true)
      _snackbarMessage.value = "App PIN lock disabled"
    }
  }

  fun verifyBusinessPin(pin: String): Boolean {
    val hash = activeBusiness.value?.pinHash.orEmpty()
    return PinSecurityHelper.verifyPin(pin, hash)
  }

  fun resetActiveBusinessData(onDone: () -> Unit = {}) {
    val biz = activeBusiness.value ?: return
    if (biz.userId != currentUserId || !activeStaffRole.value.canManageBusinessSettings) {
      _snackbarMessage.value = "Only the Business Owner can reset business data"
      return
    }
    viewModelScope.launch {
      dao.resetBusinessOperationalDataAtomically(biz.id)
      val now = System.currentTimeMillis()
      dao.upsertBankAccount(
        BankAccountEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
          businessId = biz.id,
          accountType = "CASH",
          aliasName = "Cash in Hand",
          isDefault = true,
          clientUpdatedAtMs = now,
        )
      )
      dao.upsertGodown(
        GodownEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
          businessId = biz.id,
          name = "Main Godown",
          isDefault = true,
          clientUpdatedAtMs = now,
        )
      )
      recordAuditInternal(biz.id, "RESET_BUSINESS", "Business", biz.id, "Reset operational business data")
      syncNow(silent = true)
      _snackbarMessage.value = "Business transactions & inventory reset cleanly"
      onDone()
    }
  }

  fun closeFinancialYear(newPrefix: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      val cleanPrefix = newPrefix.trim().ifBlank { "INV-FY-" }.take(16)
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
            userId = biz.userId,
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
    dobMs: Long? = null,
    contactPerson: String = "",
    customFieldsJson: String = "",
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
    val derivedPan = pan.trim().uppercase().ifBlank { IndianStates.extractPanFromGstin(cleanGstin).orEmpty() }.take(10)
    val state = IndianStates.findByCode(stateCode)
      ?: IndianStates.findByCode(biz.stateCode)
      ?: IndianStates.all.first()
    viewModelScope.launch {
      val existing = existingId?.let { dao.getPartyById(it) }
      val party =
        (existing ?: PartyEntity(id = existingId ?: LekhaDao.newId(), userId = biz.userId, businessId = biz.id, name = cleanName)).copy(
          id = existingId ?: existing?.id ?: LekhaDao.newId(),
          userId = existing?.userId ?: biz.userId,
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
          pan = derivedPan,
          creditPeriodDays = creditPeriodDays.coerceAtLeast(0),
          categoryId = categoryId,
          shippingAddress = shippingAddress.trim().take(300),
          dobMs = dobMs,
          notes = notes.trim().take(500),
          contactPerson = contactPerson.trim().take(120),
          customFieldsJson = customFieldsJson.take(1000),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      dao.upsertParty(party)
      recordAuditInternal(biz.id, if (existingId == null) "CREATE_PARTY" else "UPDATE_PARTY", "Party", party.id, party.name)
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
      recordAuditInternal(party.businessId, "DELETE_PARTY", "Party", party.id, party.name)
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
    expiryMs: Long? = null,
    imageUri: String = "",
    purchaseTaxInclusive: Boolean = false,
    customFieldsJson: String? = null,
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
        (existing ?: ItemEntity(id = existingId ?: LekhaDao.newId(), userId = biz.userId, businessId = biz.id, name = cleanName)).copy(
          id = existingId ?: existing?.id ?: LekhaDao.newId(),
          userId = existing?.userId ?: biz.userId,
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
          expiryMs = expiryMs,
          serialTracking = serialTracking,
          imageUri = imageUri.take(300),
          purchaseTaxInclusive = purchaseTaxInclusive,
          customFieldsJson = customFieldsJson ?: existing?.customFieldsJson.orEmpty(),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      dao.upsertItem(item)
      recordAuditInternal(biz.id, if (existingId == null) "CREATE_ITEM" else "UPDATE_ITEM", "Item", item.id, item.name)
      syncNow(silent = true)
      _snackbarMessage.value = if (existingId == null) "Item saved" else "Item updated"
      onDone(item)
    }
  }

  fun adjustItemStock(
    item: ItemEntity,
    deltaMilli: Long,
    remarks: String = "Manual stock adjustment",
    godownId: String = "",
  ) {
    if (!activeStaffRole.value.canEditItemsAndParties) {
      _snackbarMessage.value = "Current role cannot adjust inventory"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val allowNeg = activeBusiness.value?.allowNegativeStock == true
      val rawQty = item.stockQtyMilli + deltaMilli
      dao.upsertItem(
        item.copy(
          stockQtyMilli = if (allowNeg) rawQty else rawQty.coerceAtLeast(0L),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
      if (godownId.isNotBlank()) {
        val gStock = dao.getItemGodownStock(item.id, godownId)
        val rawGQty = (gStock?.qtyMilli ?: 0L) + deltaMilli
        dao.upsertItemGodownStock(
          ItemGodownStockEntity(
            id = gStock?.id ?: LekhaDao.newId(),
            userId = item.userId,
            businessId = item.businessId,
            itemId = item.id,
            godownId = godownId,
            qtyMilli = if (allowNeg) rawGQty else rawGQty.coerceAtLeast(0L),
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
      dao.upsertStockMovement(
        StockMovementEntity(
          id = LekhaDao.newId(),
          userId = item.userId,
          businessId = item.businessId,
          itemId = item.id,
          godownId = godownId,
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
    bulkUpdateItems(itemIds = itemIds, newTaxRateBps = newTaxRateBps, pricePctDelta = null)
  }

  fun bulkUpdateItems(itemIds: Set<String>, newTaxRateBps: Int?, pricePctDelta: Double?) {
    if (itemIds.isEmpty()) return
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      for (id in itemIds) {
        val it = dao.getItemById(id) ?: continue
        val nextSale =
          if (pricePctDelta != null && pricePctDelta != 0.0) {
            kotlin.math.round(it.salePricePaise * (1.0 + pricePctDelta / 100.0)).toLong().coerceAtLeast(0L)
          } else it.salePricePaise
        val nextRate = newTaxRateBps?.coerceIn(0, 4000) ?: it.taxRateBps
        dao.upsertItem(
          it.copy(
            taxRateBps = nextRate,
            salePricePaise = nextSale,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Bulk updated ${itemIds.size} items"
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
    redeemedLoyaltyPoints: Long = 0L,
    invoiceDateMs: Long? = null,
    dueDateMs: Long? = null,
    shippingAddress: String = "",
    poNumber: String = "",
    ewayBillNo: String = "",
    vehicleNo: String = "",
    transporterName: String = "",
    transportDistanceKm: Int = 0,
    chequeStatus: String = "CLEARED",
    chequeDateMs: Long? = null,
    bankName: String = "",
    extraChargesJson: String = "",
    customColumnsJson: String = "",
    onCreated: (String) -> Unit,
  ) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canCreateOrEditVouchers) {
      _snackbarMessage.value = "Current role (${activeStaffRole.value.label}) has read-only billing access"
      return
    }
    if (lines.isEmpty()) {
      _snackbarMessage.value = "Add at least one item to create ${voucherType.shortLabel}"
      return
    }
    viewModelScope.launch {
      val isOutward =
        voucherType != VoucherType.PURCHASE &&
          voucherType != VoucherType.PURCHASE_ORDER &&
          voucherType != VoucherType.DEBIT_NOTE
      val effectiveGst = if (isOutward && biz.gstRegType != "REGULAR") false else gstInvoice
      val preLoyaltyCalc =
        GstCalculator.calculateInvoice(
          lines = lines,
          businessStateCode = biz.stateCode,
          partyStateCode = party.stateCode,
          gstInvoice = effectiveGst,
          invoiceDiscountPaise = invoiceDiscountPaise,
          additionalChargesPaise = additionalChargesPaise,
          autoRoundOff = autoRoundOff,
          tdsRateBps = tdsRateBps,
          tcsRateBps = tcsRateBps,
        )
      val effectiveRedeemedPts =
        if (biz.loyaltyEnabled && voucherType == VoucherType.SALES_INVOICE && redeemedLoyaltyPoints > 0L) {
          val maxByParty = party.loyaltyPoints.coerceAtLeast(0L)
          val maxByBill = (preLoyaltyCalc.grandTotalPaise / 100L).coerceAtLeast(0L)
          redeemedLoyaltyPoints.coerceIn(0L, minOf(maxByParty, maxByBill))
        } else 0L

      val calc =
        if (effectiveRedeemedPts > 0L) {
          GstCalculator.calculateInvoice(
            lines = lines,
            businessStateCode = biz.stateCode,
            partyStateCode = party.stateCode,
            gstInvoice = effectiveGst,
            invoiceDiscountPaise = invoiceDiscountPaise + (effectiveRedeemedPts * 100L),
            additionalChargesPaise = additionalChargesPaise,
            autoRoundOff = autoRoundOff,
            tdsRateBps = tdsRateBps,
            tcsRateBps = tcsRateBps,
          )
        } else {
          preLoyaltyCalc
        }
      val effectiveChequeStatus = if (paymentMode == "CHEQUE") chequeStatus else "CLEARED"
      val requestedPaid =
        if (voucherType.partyBalanceSign == 0) 0L
        else paidAtCreationPaise.coerceIn(0L, calc.grandTotalPaise)
      val invoiceAppliedPaid = if (effectiveChequeStatus == "CLEARED") requestedPaid else 0L
      val status =
        when {
          voucherType.partyBalanceSign == 0 -> "OPEN"
          calc.grandTotalPaise == 0L || invoiceAppliedPaid >= calc.grandTotalPaise -> "PAID"
          invoiceAppliedPaid > 0L -> "PARTIAL"
          else -> "UNPAID"
        }

      val fy = currentFiscalYearLabel(biz.fyStartMonth)
      val seqId = "${biz.id}:${voucherType.code}:$fy"
      val existingSeq = dao.getVoucherSequence(seqId)
      val prefix: String
      val seq: Long
      if (voucherType == VoucherType.SALES_INVOICE) {
        prefix = existingSeq?.prefix?.takeIf { it.isNotBlank() } ?: biz.invoicePrefix
        seq = maxOf(biz.nextInvoiceNumber.coerceAtLeast(1L), existingSeq?.nextSeq ?: 1L)
        dao.upsertVoucherSequence(
          VoucherSequenceEntity(
            id = seqId,
            userId = biz.userId,
            businessId = biz.id,
            voucherType = voucherType.code,
            fiscalYear = fy,
            prefix = prefix,
            nextSeq = seq + 1L,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = System.currentTimeMillis(),
          )
        )
      } else {
        prefix = existingSeq?.prefix ?: voucherType.defaultPrefix
        seq = (existingSeq?.nextSeq ?: 1L).coerceAtLeast(1L)
        dao.upsertVoucherSequence(
          VoucherSequenceEntity(
            id = seqId,
            userId = biz.userId,
            businessId = biz.id,
            voucherType = voucherType.code,
            fiscalYear = fy,
            prefix = prefix,
            nextSeq = seq + 1L,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = System.currentTimeMillis(),
          )
        )
      }

      val invNumber = "$prefix${seq.toString().padStart(4, '0')}"
      val invId = LekhaDao.newId()
      val now = System.currentTimeMillis()
      val effectiveDateMs = invoiceDateMs ?: now
      val dueMs = dueDateMs ?: (effectiveDateMs + party.creditPeriodDays.coerceAtLeast(1).toLong() * 86_400_000L)

      val invEntity =
        InvoiceEntity(
          id = invId,
          userId = biz.userId,
          businessId = biz.id,
          partyId = party.id,
          partyName = party.name,
          partyGstin = party.gstin,
          partyStateCode = party.stateCode,
          invoiceNumber = invNumber,
          invoiceSeq = seq,
          invoiceDateMs = effectiveDateMs,
          dueDateMs = dueMs,
          supplyType = calc.supplyType.name,
          gstInvoice = effectiveGst,
          subtotalPaise = calc.subtotalPaise,
          discountPaise = calc.totalDiscountPaise,
          additionalChargesPaise = calc.additionalChargesPaise,
          cgstPaise = calc.cgstPaise,
          sgstPaise = calc.sgstPaise,
          igstPaise = calc.igstPaise,
          roundOffPaise = calc.roundOffPaise,
          grandTotalPaise = calc.grandTotalPaise,
          paidPaise = invoiceAppliedPaid,
          status = status,
          notes =
            listOfNotNull(
              notes.trim().takeIf { it.isNotEmpty() },
              if (effectiveRedeemedPts > 0L) "Redeemed $effectiveRedeemedPts loyalty pts" else null,
            ).joinToString(" • ").take(500),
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
          shippingAddress = shippingAddress.trim().take(300),
          poNumber = poNumber.trim().take(64),
          ewayBillNo = ewayBillNo.trim().take(48),
          vehicleNo = vehicleNo.trim().uppercase().take(32),
          transporterName = transporterName.trim().take(120),
          transportDistanceKm = transportDistanceKm.coerceAtLeast(0),
          createdByStaffId = activeStaffMember.value?.id.orEmpty(),
          createdByStaffName = activeStaffMember.value?.name ?: "Owner",
          extraChargesJson = extraChargesJson.take(4000),
          customColumnsJson = customColumnsJson.take(4000),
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
            variantId = c.variantId,
            customColumnsJson = c.customColumnsJson,
          )
        }

      val payDirection = if (voucherType in listOf(VoucherType.PURCHASE, VoucherType.CREDIT_NOTE)) "OUT" else "IN"
      val upfrontPayment =
        if (requestedPaid > 0L) {
          PaymentEntity(
            id = LekhaDao.newId(),
            userId = biz.userId,
            businessId = biz.id,
            partyId = party.id,
            partyName = party.name,
            invoiceId = invId,
            direction = payDirection,
            paymentMode = paymentMode,
            amountPaise = requestedPaid,
            paymentDateMs = effectiveDateMs,
            referenceNo = "",
            notes = "Payment on $invNumber",
            deleted = false,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
            accountId = accountId,
            chequeStatus = effectiveChequeStatus,
            chequeDateMs = chequeDateMs,
            bankName = bankName.trim().take(100),
            receiptNumber = nextSequentialDocNumber("REC", payments.value.map { it.receiptNumber }),
          )
        } else null

      dao.createInvoiceAtomically(
        invoice = invEntity,
        lines = lineEntities,
        upfrontPayment = upfrontPayment,
        redeemedLoyaltyPoints = effectiveRedeemedPts,
      )
      recordAuditInternal(biz.id, "CREATE_VOUCHER", voucherType.code, invId, "$invNumber (${party.name})")
      if (cashfreeClient.isConfigured && biz.referredByCode.isNotBlank()) {
        val totalBills = invoices.value.count { !it.invoice.deleted } + 1
        if (totalBills >= 3) {
          cashfreeClient.claimReferralReward(billCount = totalBills).onSuccess { res ->
            if (res.rewarded && !res.alreadyRewarded) {
              syncRepo.fetchEntitlement(currentUserId).getOrNull()?.let { remote ->
                prefs.applyRemoteEntitlement(remote)
              }
              _snackbarMessage.value = "Referral bonus unlocked! +${res.bonusDays} days of Karobar Plus added."
            }
          }
        }
      }
      syncNow(silent = true)
      _snackbarMessage.value = "${voucherType.shortLabel} $invNumber saved"
      onCreated(invId)
    }
  }

  fun updateVoucher(
    invoiceId: String,
    party: PartyEntity,
    lines: List<InvoiceLineInput>,
    gstInvoice: Boolean,
    invoiceDiscountPaise: Long,
    additionalChargesPaise: Long,
    autoRoundOff: Boolean,
    notes: String,
    tdsRateBps: Int = 0,
    tcsRateBps: Int = 0,
    taxSourceName: String = "",
    currencyCode: String = "INR",
    exchangeRate: Double = 1.0,
    godownId: String = "",
    invoiceDateMs: Long? = null,
    dueDateMs: Long? = null,
    shippingAddress: String = "",
    poNumber: String = "",
    ewayBillNo: String = "",
    vehicleNo: String = "",
    transporterName: String = "",
    transportDistanceKm: Int = 0,
    extraChargesJson: String = "",
    customColumnsJson: String = "",
    onUpdated: (String) -> Unit,
  ) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canCreateOrEditVouchers) {
      _snackbarMessage.value = "Current role cannot edit vouchers"
      return
    }
    if (lines.isEmpty()) {
      _snackbarMessage.value = "Add at least one line item"
      return
    }
    viewModelScope.launch {
      val existing = dao.getInvoiceWithLines(invoiceId) ?: return@launch
      val old = existing.invoice
      val vType = VoucherType.fromCode(old.voucherType)
      val isOutward =
        vType != VoucherType.PURCHASE &&
          vType != VoucherType.PURCHASE_ORDER &&
          vType != VoucherType.DEBIT_NOTE
      val effectiveGst = if (isOutward && biz.gstRegType != "REGULAR") false else gstInvoice
      val calc =
        GstCalculator.calculateInvoice(
          lines = lines,
          businessStateCode = biz.stateCode,
          partyStateCode = party.stateCode,
          gstInvoice = effectiveGst,
          invoiceDiscountPaise = invoiceDiscountPaise,
          additionalChargesPaise = additionalChargesPaise,
          autoRoundOff = autoRoundOff,
          tdsRateBps = tdsRateBps,
          tcsRateBps = tcsRateBps,
        )
      val newInv =
        old.copy(
          partyId = party.id,
          partyName = party.name,
          partyGstin = party.gstin,
          partyStateCode = party.stateCode,
          invoiceDateMs = invoiceDateMs ?: old.invoiceDateMs,
          dueDateMs = dueDateMs ?: old.dueDateMs,
          supplyType = calc.supplyType.name,
          gstInvoice = effectiveGst,
          subtotalPaise = calc.subtotalPaise,
          discountPaise = calc.totalDiscountPaise,
          additionalChargesPaise = calc.additionalChargesPaise,
          cgstPaise = calc.cgstPaise,
          sgstPaise = calc.sgstPaise,
          igstPaise = calc.igstPaise,
          roundOffPaise = calc.roundOffPaise,
          grandTotalPaise = calc.grandTotalPaise,
          notes = notes.trim().take(500),
          tdsPaise = calc.tdsPaise,
          tcsPaise = calc.tcsPaise,
          taxSourceName = taxSourceName.take(64),
          cessPaise = calc.cessPaise,
          currencyCode = currencyCode.take(8),
          exchangeRateMicros = (exchangeRate * 1_000_000.0).toLong().coerceAtLeast(1L),
          godownId = godownId,
          shippingAddress = shippingAddress.trim().take(300),
          poNumber = poNumber.trim().take(64),
          ewayBillNo = ewayBillNo.trim().take(48),
          vehicleNo = vehicleNo.trim().uppercase().take(32),
          transporterName = transporterName.trim().take(120),
          transportDistanceKm = transportDistanceKm.coerceAtLeast(0),
          createdByStaffId = activeStaffMember.value?.id.orEmpty(),
          createdByStaffName = activeStaffMember.value?.name ?: "Owner",
          extraChargesJson = extraChargesJson.take(4000),
          customColumnsJson = customColumnsJson.take(4000),
        )
      val newLineEntities =
        calc.lines.map { c ->
          InvoiceLineEntity(
            id = LekhaDao.newId(),
            invoiceId = invoiceId,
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
            variantId = c.variantId,
            customColumnsJson = c.customColumnsJson,
          )
        }
      dao.updateInvoiceAtomically(invoiceId, newInv, newLineEntities)
      recordAuditInternal(biz.id, "EDIT_VOUCHER", vType.code, invoiceId, "${old.invoiceNumber} updated")
      syncNow(silent = true)
      _snackbarMessage.value = "${old.invoiceNumber} updated"
      onUpdated(invoiceId)
    }
  }

  fun duplicateVoucher(sourceId: String, onCreated: (String) -> Unit) {
    viewModelScope.launch {
      val src = dao.getInvoiceWithLines(sourceId) ?: return@launch
      val vType = VoucherType.fromCode(src.invoice.voucherType)
      convertVoucherToTarget(sourceId, vType, onCreated)
    }
  }

  fun convertVoucherToTarget(
    sourceId: String,
    targetType: VoucherType,
    onConverted: (String) -> Unit,
  ) {
    viewModelScope.launch {
      val src = dao.getInvoiceWithLines(sourceId) ?: return@launch
      if (src.invoice.status == "CONVERTED" || src.invoice.status == "CANCELLED") {
        _snackbarMessage.value = "This voucher is already ${src.invoice.status.lowercase()}."
        return@launch
      }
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
            variantId = l.variantId,
          )
        }
      createVoucher(
        voucherType = targetType,
        party = party,
        lines = lineInputs,
        gstInvoice = src.invoice.gstInvoice,
        invoiceDiscountPaise = src.invoice.discountPaise,
        additionalChargesPaise = src.invoice.additionalChargesPaise,
        autoRoundOff = true,
        paidAtCreationPaise = 0L,
        paymentMode = "CASH",
        notes = "Based on ${src.invoice.invoiceNumber}",
        godownId = src.invoice.godownId,
        shippingAddress = src.invoice.shippingAddress,
        poNumber = src.invoice.poNumber,
        sourceVoucherId = src.invoice.id,
        onCreated = { newId ->
          if (VoucherType.fromCode(src.invoice.voucherType).convertsTo != null) {
            viewModelScope.launch { dao.markInvoiceConverted(src.invoice.id) }
          }
          onConverted(newId)
        },
      )
    }
  }

  fun convertVoucherPartial(
    sourceId: String,
    targetType: VoucherType,
    selectedLines: List<InvoiceLineInput>,
    returnReason: String = "",
    onConverted: (String) -> Unit,
  ) {
    if (selectedLines.isEmpty()) {
      _snackbarMessage.value = tr("Select at least one item with positive quantity", "कम से कम 1 आइटम मात्रा चुनें", "ઓછામાં ઓછી 1 આઇટમ જથ્થો પસંદ કરો", "Kam se kam 1 item qty select karo")
      return
    }
    viewModelScope.launch {
      val src = dao.getInvoiceWithLines(sourceId) ?: return@launch
      if (src.invoice.status == "CONVERTED" || src.invoice.status == "CANCELLED") {
        _snackbarMessage.value = "This voucher is already ${src.invoice.status.lowercase()}."
        return@launch
      }
      val party = dao.getPartyById(src.invoice.partyId) ?: return@launch
      val reasonPrefix = if (returnReason.isNotBlank()) "Reason: $returnReason | " else ""
      createVoucher(
        voucherType = targetType,
        party = party,
        lines = selectedLines,
        gstInvoice = src.invoice.gstInvoice,
        invoiceDiscountPaise = 0L,
        additionalChargesPaise = 0L,
        autoRoundOff = true,
        paidAtCreationPaise = 0L,
        paymentMode = "CASH",
        notes = "${reasonPrefix}Based on ${src.invoice.invoiceNumber}".take(400),
        godownId = src.invoice.godownId,
        shippingAddress = src.invoice.shippingAddress,
        poNumber = src.invoice.poNumber,
        sourceVoucherId = src.invoice.id,
        onCreated = { newId ->
          if (VoucherType.fromCode(src.invoice.voucherType).convertsTo != null) {
            viewModelScope.launch { dao.markInvoiceConverted(src.invoice.id) }
          }
          onConverted(newId)
        },
      )
    }
  }

  fun mergeChallansToInvoice(
    challanIds: List<String>,
    onCreated: (String) -> Unit,
  ) {
    if (challanIds.isEmpty()) return
    viewModelScope.launch {
      val sources = challanIds.mapNotNull { dao.getInvoiceWithLines(it) }
        .filter { it.invoice.status != "CONVERTED" && it.invoice.status != "CANCELLED" }
      val first = sources.firstOrNull() ?: run {
        _snackbarMessage.value = "Selected challans are already converted or cancelled."
        return@launch
      }
      val partyId = first.invoice.partyId
      if (sources.any { it.invoice.partyId != partyId }) {
        _snackbarMessage.value = tr("Select challans belonging to the same party", "एक ही पार्टी के चालान चुनें", "એક જ પાર્ટીના ચલણ પસંદ કરો", "Ek hi party ke challans select karo")
        return@launch
      }
      val party = dao.getPartyById(partyId) ?: return@launch
      val mergedLines =
        sources.flatMap { src ->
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
              variantId = l.variantId,
            )
          }
        }
      val refs = sources.joinToString(", ") { it.invoice.invoiceNumber }
      createVoucher(
        voucherType = VoucherType.SALES_INVOICE,
        party = party,
        lines = mergedLines,
        gstInvoice = first.invoice.gstInvoice,
        invoiceDiscountPaise = 0L,
        additionalChargesPaise = 0L,
        autoRoundOff = true,
        paidAtCreationPaise = 0L,
        paymentMode = "CASH",
        notes = "Merged Challans: $refs".take(450),
        godownId = first.invoice.godownId,
        shippingAddress = first.invoice.shippingAddress,
        poNumber = first.invoice.poNumber,
        sourceVoucherId = first.invoice.id,
        onCreated = { newId ->
          viewModelScope.launch {
            sources.forEach { s -> dao.markInvoiceConverted(s.invoice.id) }
          }
          onCreated(newId)
        },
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
    chequeStatus: String = "CLEARED",
    chequeDateMs: Long? = null,
    bankName: String = "",
    discountPaise: Long = 0L,
    onDone: () -> Unit = {},
  ) {
    val biz = activeBusiness.value ?: return
    if (amountPaise <= 0L && discountPaise <= 0L) {
      _snackbarMessage.value = "Enter a valid payment amount"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val effectiveChequeStatus = if (paymentMode == "CHEQUE") chequeStatus else "CLEARED"
      val recNo = nextSequentialDocNumber("REC", payments.value.map { it.receiptNumber })
      val payment =
        PaymentEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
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
          chequeStatus = effectiveChequeStatus,
          chequeDateMs = chequeDateMs,
          bankName = bankName.trim().take(100),
          discountPaise = discountPaise.coerceAtLeast(0L),
          receiptNumber = recNo,
        )
      dao.recordPaymentAtomically(payment)
      recordAuditInternal(biz.id, "RECORD_PAYMENT", "Payment", payment.id, "${party.name} ${paymentMode} ${GstCalculator.formatInr(amountPaise)}")
      syncNow(silent = true)
      _snackbarMessage.value =
        if (paymentMode == "CHEQUE" && effectiveChequeStatus == "PENDING") {
          "Post-dated cheque logged as PENDING clearance"
        } else if (direction == "IN") {
          "Payment received recorded"
        } else {
          "Payment out recorded"
        }
      onDone()
    }
  }

  fun updateChequeStatus(paymentId: String, newStatus: String) {
    viewModelScope.launch {
      dao.updateChequeStatusAtomically(paymentId, newStatus)
      syncNow(silent = true)
      _snackbarMessage.value = "Cheque marked $newStatus"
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
      val recNo = nextSequentialDocNumber("REC", payments.value.map { it.receiptNumber })
      val payment =
        PaymentEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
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
          receiptNumber = recNo,
        )
      dao.recordMultiInvoicePaymentAtomically(payment, allocations)
      syncNow(silent = true)
      _snackbarMessage.value = "Payment linked to ${allocations.size} bills"
      onDone()
    }
  }

  fun cancelInvoice(invoiceId: String) {
    if (!activeStaffRole.value.canCreateOrEditVouchers) {
      _snackbarMessage.value = "Current role cannot cancel vouchers"
      return
    }
    viewModelScope.launch {
      dao.cancelInvoiceAtomically(invoiceId)
      activeBusiness.value?.let { recordAuditInternal(it.id, "CANCEL_VOUCHER", "Invoice", invoiceId, "Cancelled voucher") }
      syncNow(silent = true)
      _snackbarMessage.value = "Voucher cancelled and stock/payments restored"
    }
  }

  fun moveToRecycleBin(invoiceId: String) {
    if (!activeStaffRole.value.canDeleteOrReset) {
      _snackbarMessage.value = "Only Admin or Manager can delete vouchers"
      return
    }
    viewModelScope.launch {
      dao.moveInvoiceToRecycleBinAtomically(invoiceId)
      activeBusiness.value?.let { recordAuditInternal(it.id, "BIN_VOUCHER", "Invoice", invoiceId, "Moved to Recycle Bin") }
      syncNow(silent = true)
      _snackbarMessage.value = "Moved to Recycle Bin"
    }
  }

  fun recoverFromRecycleBin(invoiceId: String) {
    viewModelScope.launch {
      dao.recoverInvoiceFromRecycleBinAtomically(invoiceId)
      activeBusiness.value?.let { recordAuditInternal(it.id, "RESTORE_VOUCHER", "Invoice", invoiceId, "Restored from Recycle Bin") }
      syncNow(silent = true)
      _snackbarMessage.value = "Voucher restored from Recycle Bin"
    }
  }

  fun purgeFromRecycleBin(invoiceId: String) {
    val biz = activeBusiness.value ?: return
    if (biz.userId != currentUserId || !activeStaffRole.value.canDeleteOrReset) {
      _snackbarMessage.value = "Only the Business Owner can permanently delete vouchers"
      return
    }
    viewModelScope.launch {
      dao.hardDeleteInvoice(invoiceId)
      syncRepo.deleteRemoteInvoice(biz.userId, biz.id, invoiceId)
      recordAuditInternal(biz.id, "PURGE_VOUCHER", "Invoice", invoiceId, "Permanently purged")
      _snackbarMessage.value = "Permanently deleted from device & cloud"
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
          userId = biz.userId,
          businessId = biz.id,
          name = clean.take(60),
          categoryType = categoryType,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Category '$clean' added"
    }
  }

  fun renameCategory(category: CategoryEntity, newName: String) {
    val clean = newName.trim().take(60)
    if (clean.isEmpty()) return
    viewModelScope.launch {
      dao.upsertCategory(
        category.copy(
          name = clean,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Category renamed to '$clean'"
    }
  }

  fun deleteCategory(category: CategoryEntity) {
    viewModelScope.launch {
      dao.deleteCategoryAndClearRefsAtomically(category)
      syncNow(silent = true)
      _snackbarMessage.value = tr("Category '${category.name}' removed", "श्रेणी '${category.name}' हटाई गई", "કેટેગરી '${category.name}' દૂર કરી", "Category '${category.name}' hatayi gayi")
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
          userId = biz.userId,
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

  fun updateGodown(godown: GodownEntity, name: String, address: String) {
    if (!activeStaffRole.value.canEditItemsAndParties) {
      _snackbarMessage.value = "Current role cannot edit warehouses"
      return
    }
    val clean = name.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      dao.upsertGodown(
        godown.copy(
          name = clean.take(80),
          address = address.trim().take(200),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Godown '$clean' updated"
    }
  }

  fun deleteGodown(godown: GodownEntity) {
    if (!activeStaffRole.value.canDeleteOrReset) {
      _snackbarMessage.value = "Only Admin or Manager can delete warehouses"
      return
    }
    if (godown.isDefault || godowns.value.size <= 1) {
      _snackbarMessage.value = "Cannot delete default or sole warehouse"
      return
    }
    viewModelScope.launch {
      dao.upsertGodown(
        godown.copy(
          deleted = true,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Godown '${godown.name}' deleted"
    }
  }

  fun deletePayment(payment: PaymentEntity) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canDeleteOrReset) {
      _snackbarMessage.value = "Only Admin or Manager can delete payments"
      return
    }
    viewModelScope.launch {
      dao.deletePaymentAtomically(payment.id)
      recordAuditInternal(biz.id, "DELETE_PAYMENT", "Payment", payment.id, "${payment.receiptNumber.ifBlank { payment.partyName }} ${GstCalculator.formatInr(payment.amountPaise)}")
      syncNow(silent = true)
      _snackbarMessage.value = "Payment deleted and ledger reversed"
    }
  }

  fun updatePayment(
    oldPayment: PaymentEntity,
    amountPaise: Long,
    paymentMode: String,
    referenceNo: String,
    notes: String,
    discountPaise: Long,
  ) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canRecordPaymentsAndExpenses) {
      _snackbarMessage.value = "Current role cannot edit payments"
      return
    }
    viewModelScope.launch {
      val updated =
        oldPayment.copy(
          amountPaise = amountPaise.coerceAtLeast(0L),
          paymentMode = paymentMode,
          referenceNo = referenceNo.trim().take(64),
          notes = notes.trim().take(300),
          discountPaise = discountPaise.coerceAtLeast(0L),
        )
      dao.updatePaymentAtomically(oldPayment, updated)
      recordAuditInternal(biz.id, "EDIT_PAYMENT", "Payment", oldPayment.id, "${oldPayment.partyName} -> ${GstCalculator.formatInr(amountPaise)}")
      syncNow(silent = true)
      _snackbarMessage.value = "Payment updated"
    }
  }

  fun deleteCashBankTxn(txnId: String) {
    if (!activeStaffRole.value.canDeleteOrReset) {
      _snackbarMessage.value = "Only Admin or Manager can reverse cash/bank entries"
      return
    }
    viewModelScope.launch {
      dao.deleteCashBankTxnAtomically(txnId)
      syncNow(silent = true)
      _snackbarMessage.value = "Cash/Bank entry reversed"
    }
  }

  fun updateCashBankTxn(oldTxn: CashBankTxnEntity, newAmountPaise: Long, newNotes: String) {
    if (!activeStaffRole.value.canDeleteOrReset) {
      _snackbarMessage.value = "Only Admin or Manager can edit cash/bank entries"
      return
    }
    if (newAmountPaise <= 0L) {
      _snackbarMessage.value = "Enter a valid positive amount"
      return
    }
    viewModelScope.launch {
      dao.updateCashBankTxnAtomically(oldTxn, newAmountPaise, newNotes)
      syncNow(silent = true)
      _snackbarMessage.value = "Cash/Bank entry updated"
    }
  }

  fun recordLoanEmiPayment(
    loanAccount: BankAccountEntity,
    sourceAccountId: String,
    principalPaise: Long,
    interestPaise: Long,
    notes: String,
  ) {
    val biz = activeBusiness.value ?: return
    val totalEmiPaise = principalPaise.coerceAtLeast(0L) + interestPaise.coerceAtLeast(0L)
    if (totalEmiPaise <= 0L) {
      _snackbarMessage.value = "Enter principal or interest amount"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val noteClean = notes.trim().ifBlank { "Loan EMI (${loanAccount.aliasName})" }
      // Principal component reduces outstanding loan balance
      if (principalPaise > 0L) {
        dao.recordCashBankTxnAtomically(
          CashBankTxnEntity(
            id = LekhaDao.newId(),
            userId = biz.userId,
            businessId = biz.id,
            accountId = loanAccount.id,
            counterAccountId = sourceAccountId,
            txnType = "REDUCE",
            amountPaise = principalPaise,
            notes = "$noteClean [Principal]".take(250),
            txnDateMs = now,
          )
        )
      }
      // Pay total EMI from source bank/cash account if selected, and log interest as expense
      if (interestPaise > 0L) {
        val srcAccountType = bankAccounts.value.firstOrNull { it.id == sourceAccountId }?.accountType
        val expNum = nextSequentialDocNumber("EXP", expenses.value.map { it.expenseNumber })
        dao.recordExpenseAtomically(
          ExpenseEntity(
            id = LekhaDao.newId(),
            userId = biz.userId,
            businessId = biz.id,
            expenseNumber = expNum,
            categoryName = "Bank & Loan Interest",
            paymentMode = if (srcAccountType == "CASH") "CASH" else "BANK",
            accountId = sourceAccountId,
            amountPaise = interestPaise,
            gstPaise = 0L,
            gstRateBps = 0,
            notes = "$noteClean [Interest]".take(250),
            expenseDateMs = now,
          )
        )
      }
      if (principalPaise > 0L && sourceAccountId.isNotBlank()) {
        dao.recordCashBankTxnAtomically(
          CashBankTxnEntity(
            id = LekhaDao.newId(),
            userId = biz.userId,
            businessId = biz.id,
            accountId = sourceAccountId,
            counterAccountId = loanAccount.id,
            txnType = "REDUCE",
            amountPaise = principalPaise,
            notes = "$noteClean [Principal Paid]".take(250),
            txnDateMs = now,
          )
        )
      }
      recordAuditInternal(biz.id, "RECORD_LOAN_EMI", "BankAccount", loanAccount.id, "$noteClean: P=${GstCalculator.formatInr(principalPaise)}, I=${GstCalculator.formatInr(interestPaise)}")
      syncNow(silent = true)
      _snackbarMessage.value = "Loan EMI recorded (${GstCalculator.formatInr(totalEmiPaise)})"
    }
  }

  fun transferGodownStock(itemId: String, fromGodownId: String, toGodownId: String, qtyMilli: Long, remarks: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      dao.transferGodownStockAtomically(biz.userId, biz.id, itemId, fromGodownId, toGodownId, qtyMilli, remarks)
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
          userId = biz.userId,
          businessId = biz.id,
          partyId = partyId,
          itemId = itemId,
          customPricePaise = customPricePaise.coerceAtLeast(0L),
        )
      )
      _snackbarMessage.value = "Party-wise custom rate saved"
    }
  }

  fun deletePartyItemPrice(priceId: String) {
    viewModelScope.launch {
      dao.deletePartyItemPrice(priceId)
      _snackbarMessage.value = "Custom rate removed"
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
    loanInterestRateBps: Int = 0,
    loanTenureMonths: Int = 0,
    loanEmiDay: Int = 5,
  ) {
    val biz = activeBusiness.value ?: return
    val clean = aliasName.trim()
    if (clean.isEmpty()) {
      _snackbarMessage.value = tr("Account name is required", "खाते का नाम आवश्यक है", "ખાતાનું નામ જરૂરી છે", "Account naam zaroori hai")
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      dao.upsertBankAccount(
        BankAccountEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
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
          loanInterestRateBps = loanInterestRateBps.coerceIn(0, 6000),
          loanTenureMonths = loanTenureMonths.coerceIn(0, 360),
          loanEmiDay = loanEmiDay.coerceIn(1, 28),
          loanStartMs = if (accountType == "LOAN") now else 0L,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = tr("Account '$clean' added", "खाता '$clean' जोड़ा गया", "ખાતું '$clean' ઉમેરાયું", "Account '$clean' joda gaya")
    }
  }

  fun updateBankAccount(
    existing: BankAccountEntity,
    accountType: String,
    aliasName: String,
    accountNoMasked: String,
    ifsc: String,
    bankName: String,
    branchName: String,
    upiId: String,
    loanInterestRateBps: Int = existing.loanInterestRateBps,
    loanTenureMonths: Int = existing.loanTenureMonths,
    loanEmiDay: Int = existing.loanEmiDay,
  ) {
    val clean = aliasName.trim()
    if (clean.isEmpty()) {
      _snackbarMessage.value = tr("Account name is required", "खाते का नाम आवश्यक है", "ખાતાનું નામ જરૂરી છે", "Account naam zaroori hai")
      return
    }
    viewModelScope.launch {
      dao.upsertBankAccount(
        existing.copy(
          accountType = accountType,
          aliasName = clean.take(80),
          accountNoMasked = accountNoMasked.trim().take(32),
          ifsc = ifsc.trim().uppercase().take(16),
          bankName = bankName.trim().take(120),
          branchName = branchName.trim().take(120),
          upiId = upiId.trim().take(100),
          loanInterestRateBps = loanInterestRateBps.coerceIn(0, 6000),
          loanTenureMonths = loanTenureMonths.coerceIn(0, 360),
          loanEmiDay = loanEmiDay.coerceIn(1, 28),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = tr("Account '$clean' updated", "खाता '$clean' अपडेट हुआ", "ખાતું '$clean' અપડેટ થયું", "Account '$clean' update hua")
    }
  }

  fun deleteBankAccount(account: BankAccountEntity) {
    if (account.isDefault) {
      _snackbarMessage.value = "Default Cash account cannot be deleted"
      return
    }
    viewModelScope.launch {
      dao.upsertBankAccount(
        account.copy(
          deleted = true,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Account removed"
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
          userId = biz.userId,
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
      val gstPaise = computeInclusiveGstPaise(amountPaise, clampedBps)
      val num = nextSequentialDocNumber("EXP", expenses.value.map { it.expenseNumber })
      dao.recordExpenseAtomically(
        ExpenseEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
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
      dao.deleteExpenseAtomically(exp.id)
      recordAuditInternal(exp.businessId, "DELETE_EXPENSE", "Expense", exp.id, "${exp.expenseNumber} reversed")
      syncNow(silent = true)
      _snackbarMessage.value = "Expense deleted & account balance refunded"
    }
  }

  fun savePartyReminder(party: PartyEntity, title: String, notes: String, daysFromNow: Int) {
    val biz = activeBusiness.value ?: return
    if (title.isBlank()) return
    viewModelScope.launch {
      dao.upsertPartyReminder(
        PartyReminderEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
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

  fun markPartyReminded(partyId: String) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      dao.markPartyReminded(
        partyId = partyId,
        remindedAtMs = now,
        syncStatus = SyncStatus.PENDING_UPSERT,
        updatedAtMs = now,
      )
      syncNow(silent = true)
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
            userId = biz.userId,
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
      val parsed = BackupAndImportManager.parseItemsCsv(csvText, biz.userId, biz.id)
      parsed.forEach { dao.upsertItem(it) }
      syncNow(silent = true)
      _snackbarMessage.value = "Imported ${parsed.size} items from CSV"
    }
  }

  fun importPartiesCsv(csvText: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      val parsed = BackupAndImportManager.parsePartiesCsv(csvText, biz.userId, biz.id, biz.stateCode)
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
      itemGodownStocks = itemGodownStocks.value,
      stockMovements = stockMovements.value,
      itemSerials = itemSerials.value,
      partyItemPrices = partyItemPrices.value,
      cashBankTxns = cashBankTxns.value,
      partyReminders = partyReminders.value,
      voucherSequences = voucherSequences.value,
      recurringTemplates = recurringTemplates.value,
      staffMembers = staffMembers.value,
      staffAttendance = staffAttendance.value,
      staffSalaryPayments = staffSalaryPayments.value,
      partyAddresses = partyAddresses.value,
      itemVariants = itemVariants.value,
      expenseLines = expenseLines.value,
      itemBatches = itemBatches.value,
      auditLogs = auditLogs.value,
    )
  }

  fun restoreFromJsonBackup(jsonText: String) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      BackupAndImportManager.restoreFullBackupJson(jsonText, biz.userId, biz, dao).fold(
        onSuccess = { sum ->
          syncNow(silent = true)
          _snackbarMessage.value =
            "Restored ${sum.partiesRestored} parties, ${sum.itemsRestored} items, ${sum.vouchersRestored} bills"
        },
        onFailure = { e -> _snackbarMessage.value = "Invalid backup JSON: ${e.message}" },
      )
    }
  }

  // Recurring Templates (M-E02 + Recurring Expenses)
  fun saveRecurringTemplate(
    title: String,
    party: PartyEntity,
    voucherType: VoucherType,
    frequency: String,
    intervalCount: Int,
    lines: List<RecurringLineSpec>,
    notes: String,
    existingId: String? = null,
    typeCodeOverride: String? = null,
  ) {
    val biz = activeBusiness.value ?: return
    if (title.isBlank() || lines.isEmpty()) {
      _snackbarMessage.value = tr("Title and at least 1 line item required", "शीर्षक और कम से कम 1 आइटम आवश्यक है", "શીર્ષક અને ઓછામાં ઓછી 1 આઇટમ જરૂરી છે", "Title aur kam se kam 1 line item zaroori hai")
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val existingTpl = existingId?.let { id -> recurringTemplates.value.firstOrNull { it.id == id } }
      val nextRun =
        if (existingTpl != null && existingTpl.frequency == frequency && existingTpl.intervalCount == intervalCount.coerceAtLeast(1) && existingTpl.nextRunMs > now) {
          existingTpl.nextRunMs
        } else {
          RecurringScheduleHelper.computeNextRunMs(now, frequency, intervalCount)
        }
      val tpl =
        RecurringTemplateEntity(
          id = existingId ?: LekhaDao.newId(),
          userId = existingTpl?.userId ?: biz.userId,
          businessId = biz.id,
          title = title.trim().take(120),
          partyId = party.id,
          partyName = party.name,
          voucherType = typeCodeOverride ?: voucherType.code,
          frequency = frequency,
          intervalCount = intervalCount.coerceAtLeast(1),
          nextRunMs = nextRun,
          lastRunMs = existingTpl?.lastRunMs ?: 0L,
          active = existingTpl?.active ?: true,
          autoSendReminder = existingTpl?.autoSendReminder ?: false,
          linesJson = RecurringScheduleHelper.encodeLines(lines),
          notes = notes.trim().take(300),
          clientUpdatedAtMs = now,
        )
      dao.upsertRecurringTemplate(tpl)
      syncNow(silent = true)
      _snackbarMessage.value = tr("Recurring schedule '${tpl.title}' saved", "आवर्ती शेड्यूल '${tpl.title}' सेव हुआ", "રિકરિંગ શેડ્યૂલ '${tpl.title}' સાચવ્યું", "Recurring schedule '${tpl.title}' save hua")
    }
  }

  fun toggleRecurringTemplate(tpl: RecurringTemplateEntity) {
    viewModelScope.launch {
      dao.upsertRecurringTemplate(
        tpl.copy(
          active = !tpl.active,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
    }
  }

  fun deleteRecurringTemplate(tpl: RecurringTemplateEntity) {
    viewModelScope.launch {
      dao.upsertRecurringTemplate(
        tpl.copy(
          deleted = true,
          active = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Recurring schedule removed"
    }
  }

  fun runRecurringTemplateNow(tpl: RecurringTemplateEntity) {
    viewModelScope.launch {
      val forced = tpl.copy(nextRunMs = System.currentTimeMillis() - 1000L, active = true)
      dao.upsertRecurringTemplate(forced)
      val count = RecurringScheduleHelper.processDueTemplates(dao, System.currentTimeMillis())
      syncNow(silent = true)
      val noun = if (tpl.voucherType == "EXPENSE") "expense" else "bill"
      _snackbarMessage.value = if (count > 0) "Generated ${tpl.title} $noun" else "Could not issue $noun"
    }
  }

  // Staff Roles & Audit Trail (M-J01, M-J02, M-J03) + Zero-Cost Multi-Phone Sync
  fun saveStaffMember(
    existing: StaffMemberEntity?,
    name: String,
    phone: String,
    role: StaffRole,
    pin: String,
    dailyRatePaise: Long = existing?.dailyRatePaise ?: 0L,
    salaryCycle: String = existing?.salaryCycle ?: "MONTHLY",
    email: String = existing?.email ?: "",
  ) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canManageStaff) {
      _snackbarMessage.value = "Only Admin/Owner can manage staff"
      return
    }
    val cleanName = name.trim()
    if (cleanName.isEmpty()) {
      _snackbarMessage.value = "Staff name is required"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val hash = if (pin.isNotBlank()) PinSecurityHelper.hashPin(pin) else existing?.pinHash.orEmpty()
      val staff =
        (existing ?: StaffMemberEntity(id = LekhaDao.newId(), userId = biz.userId, businessId = biz.id, name = cleanName)).copy(
          userId = existing?.userId ?: biz.userId,
          name = cleanName.take(100),
          phone = phone.trim().take(20),
          email = email.trim().take(200),
          role = role.code,
          pinHash = hash,
          active = true,
          dailyRatePaise = dailyRatePaise.coerceAtLeast(0L),
          salaryCycle = salaryCycle.take(24),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      dao.upsertStaffMember(staff)
      recordAuditInternal(biz.id, if (existing == null) "ADD_STAFF" else "UPDATE_STAFF", "Staff", staff.id, "${staff.name} (${role.label})")
      syncNow(silent = true)
      _snackbarMessage.value = "Staff '${staff.name}' saved"
    }
  }

  fun generateStaffInvite(
    staff: StaffMemberEntity,
    targetEmail: String,
    onCodeReady: (String) -> Unit,
  ) {
    val biz = activeBusiness.value ?: return
    if (biz.userId != currentUserId) {
      _snackbarMessage.value = "Only the Business Owner can invite staff phones"
      return
    }
    viewModelScope.launch {
      syncRepo.createStaffInvite(biz, staff, targetEmail).fold(
        onSuccess = { code ->
          _snackbarMessage.value = "Invite code $code ready"
          onCodeReady(code)
        },
        onFailure = { e ->
          _snackbarMessage.value = e.localizedMessage ?: "Failed to create invite code"
        },
      )
    }
  }

  fun revokeStaffRemoteAccess(staff: StaffMemberEntity) {
    val biz = activeBusiness.value ?: return
    if (biz.userId != currentUserId) {
      _snackbarMessage.value = "Only the Business Owner can revoke phone access"
      return
    }
    viewModelScope.launch {
      syncRepo.revokeStaffRemoteAccess(biz, staff).fold(
        onSuccess = {
          recordAuditInternal(biz.id, "REVOKE_STAFF_PHONE", "Staff", staff.id, "Revoked phone sync for ${staff.name}")
          _snackbarMessage.value = "Remote phone access revoked for ${staff.name}"
        },
        onFailure = { e ->
          _snackbarMessage.value = e.localizedMessage ?: "Failed to revoke access"
        },
      )
    }
  }

  fun joinBusinessWithCode(code: String, onJoined: () -> Unit = {}) {
    val clean = code.trim().uppercase()
    if (clean.isEmpty()) {
      _snackbarMessage.value = "Enter an invite code"
      return
    }
    viewModelScope.launch {
      _syncState.value = SyncUiState.Syncing
      syncRepo.joinBusinessByInviteCode(clean).fold(
        onSuccess = { joined ->
          prefs.setActiveBusinessId(currentUserId, joined.businessId)
          syncRepo.ensureUserProfile(currentUserId, joined.businessId)
          _snackbarMessage.value = "Joined ${joined.businessName} as ${StaffRole.fromCode(joined.role).label}"
          _syncState.value = SyncUiState.Idle
          onJoined()
        },
        onFailure = { e ->
          _syncState.value = SyncUiState.OfflineOrError(e.localizedMessage ?: "Join failed")
          _snackbarMessage.value = e.localizedMessage ?: "Could not join business"
        },
      )
    }
  }

  fun deleteStaffMember(staff: StaffMemberEntity) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canManageStaff) return
    viewModelScope.launch {
      if (biz.userId == currentUserId && (staff.linkedUid.isNotBlank() || staff.inviteCode.isNotBlank())) {
        syncRepo.revokeStaffRemoteAccess(biz, staff)
      }
      dao.upsertStaffMember(
        staff.copy(
          linkedUid = "",
          inviteCode = "",
          deleted = true,
          active = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      if (activeStaffId.value == staff.id) {
        prefs.setActiveStaffId(biz.id, null)
      }
      recordAuditInternal(biz.id, "REMOVE_STAFF", "Staff", staff.id, staff.name)
      syncNow(silent = true)
      _snackbarMessage.value = "Staff member removed"
    }
  }

  fun switchStaff(staff: StaffMemberEntity?, enteredPin: String, onResult: (Boolean) -> Unit = {}) {
    val biz = activeBusiness.value ?: return
    if (isJoinedStaffDevice.value) {
      _snackbarMessage.value = "Operator role is locked by the Business Owner on this phone"
      onResult(false)
      return
    }
    viewModelScope.launch {
      if (staff == null) {
        // Switching back to Admin / Owner requires business PIN if configured
        val bizPin = biz.pinHash
        if (bizPin.isNotBlank() && !PinSecurityHelper.verifyPin(enteredPin, bizPin)) {
          _snackbarMessage.value = "Invalid Admin PIN"
          onResult(false)
          return@launch
        }
        prefs.setActiveStaffId(biz.id, null)
        _snackbarMessage.value = "Switched to Owner (Admin)"
        onResult(true)
      } else {
        if (staff.pinHash.isNotBlank() && !PinSecurityHelper.verifyPin(enteredPin, staff.pinHash)) {
          _snackbarMessage.value = "Invalid staff PIN"
          onResult(false)
          return@launch
        }
        prefs.setActiveStaffId(biz.id, staff.id)
        recordAuditInternal(biz.id, "STAFF_SWITCH", "Staff", staff.id, "Active operator: ${staff.name} (${staff.role})")
        _snackbarMessage.value = "Active staff: ${staff.name} (${StaffRole.fromCode(staff.role).label})"
        onResult(true)
      }
    }
  }

  fun parseBankStatementRows(csvText: String): List<BankStatementRow> {
    return ReportsAndComplianceEngine.parseBankStatementCsv(csvText, cashBankTxns.value)
  }

  /** Marks or updates daily staff attendance (`PRESENT`, `ABSENT`, `HALF_DAY`, `PAID_LEAVE`, `WEEKLY_OFF`). */
  fun markStaffAttendance(
    staff: StaffMemberEntity,
    dateKey: String,
    status: String,
    overtimeMinutes: Int = 0,
    overtimePayPaise: Long = 0L,
    notes: String = "",
  ) {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val existing = dao.getStaffAttendanceForDay(staff.id, dateKey)
      dao.upsertStaffAttendance(
        StaffAttendanceEntity(
          id = existing?.id ?: LekhaDao.newId(),
          userId = biz.userId,
          businessId = biz.id,
          staffId = staff.id,
          staffName = staff.name,
          dateKey = dateKey,
          status = status,
          overtimeMinutes = overtimeMinutes.coerceAtLeast(0),
          overtimePayPaise = overtimePayPaise.coerceAtLeast(0L),
          notes = notes.trim().take(200),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
      recordAuditInternal(biz.id, "MARK_ATTENDANCE", "Staff", staff.id, "${staff.name} $dateKey -> $status")
      _snackbarMessage.value = "${staff.name} marked $status for $dateKey"
    }
  }

  /** Applies default `PRESENT` to all active staff lacking a mark for [dateKey]. */
  fun markAllActiveStaffPresentForDay(dateKey: String) {
    val biz = activeBusiness.value ?: return
    val active = staffMembers.value.filter { !it.deleted && it.active }
    if (active.isEmpty()) return
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      for (member in active) {
        val existing = dao.getStaffAttendanceForDay(member.id, dateKey)
        if (existing == null) {
          dao.upsertStaffAttendance(
            StaffAttendanceEntity(
              id = LekhaDao.newId(),
              userId = biz.userId,
              businessId = biz.id,
              staffId = member.id,
              staffName = member.name,
              dateKey = dateKey,
              status = "PRESENT",
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
        }
      }
      _snackbarMessage.value = "Default PRESENT applied for $dateKey"
    }
  }

  /** Records a payroll entry (`SALARY`, `ADVANCE`, `BONUS`, `DEDUCTION`) and updates cash/bank if disbursed. */
  fun recordStaffSalaryEntry(
    staff: StaffMemberEntity,
    monthKey: String,
    entryType: String,
    amountPaise: Long,
    paymentMode: String = "CASH",
    accountId: String = "",
    notes: String = "",
  ) {
    val biz = activeBusiness.value ?: return
    if (amountPaise <= 0L) {
      _snackbarMessage.value = "Enter a valid amount"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val id = LekhaDao.newId()
      dao.upsertStaffSalaryPayment(
        StaffSalaryPaymentEntity(
          id = id,
          userId = biz.userId,
          businessId = biz.id,
          staffId = staff.id,
          staffName = staff.name,
          monthKey = monthKey,
          entryType = entryType,
          amountPaise = amountPaise,
          paymentMode = paymentMode,
          accountId = accountId,
          paidAtMs = now,
          notes = notes.trim().take(200),
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
      if ((entryType == "SALARY" || entryType == "ADVANCE" || entryType == "BONUS") && accountId.isNotBlank()) {
        val acc = dao.getBankAccountById(accountId)
        if (acc != null) {
          dao.upsertBankAccount(
            acc.copy(
              currentBalancePaise = acc.currentBalancePaise - amountPaise,
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          dao.upsertCashBankTxn(
            CashBankTxnEntity(
              id = LekhaDao.newId(),
              userId = biz.userId,
              businessId = biz.id,
              accountId = acc.id,
              txnType = "REDUCE",
              amountPaise = amountPaise,
              voucherId = id,
              notes = "Staff $entryType: ${staff.name} ($monthKey)".take(200),
              txnDateMs = now,
            )
          )
        }
      }
      recordAuditInternal(biz.id, "STAFF_PAYROLL", "Staff", staff.id, "${staff.name} $entryType ${GstCalculator.formatInr(amountPaise)}")
      syncNow(silent = true)
      _snackbarMessage.value = "$entryType recorded for ${staff.name}"
    }
  }

  fun setOverdueAlertsEnabled(enabled: Boolean) {
    viewModelScope.launch { prefs.setOverdueAlertsEnabled(enabled) }
  }

  fun setDailySummaryEnabled(enabled: Boolean) {
    viewModelScope.launch { prefs.setDailySummaryEnabled(enabled) }
  }

  fun setStaffReminderEnabled(enabled: Boolean) {
    viewModelScope.launch { prefs.setStaffReminderEnabled(enabled) }
  }

  fun saveBusinessTypedSignature(
    text: String,
    styleId: String,
    colorHex: String,
  ) {
    val biz = activeBusiness.value ?: return
    if (text.isNotBlank() && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlementState.value)) {
      _snackbarMessage.value = "Upgrade to Karobar Plus to embed signatures on invoices."
      return
    }
    val current = BusinessConfigCodec.parseInvoiceConfig(biz.invoiceSettingsJson)
    val updated = current.copy(
      signatureMode = "TYPED",
      typedSignatureText = text.trim().take(64),
      typedSignatureStyle = styleId,
      typedSignatureColorHex = colorHex.ifBlank { "#0F172A" },
    )
    viewModelScope.launch {
      prefs.setShowSignatureOnInvoice(true)
      dao.upsertBusiness(
        biz.copy(
          invoiceSettingsJson = BusinessConfigCodec.encodeInvoiceConfig(updated),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Typed signature saved"
    }
  }

  fun clearBusinessTypedSignature() {
    val biz = activeBusiness.value ?: return
    val current = BusinessConfigCodec.parseInvoiceConfig(biz.invoiceSettingsJson)
    val updated = current.copy(
      signatureMode = if (biz.signaturePath.isNotBlank()) "IMAGE" else "",
      typedSignatureText = "",
      typedSignatureStyle = "",
      typedSignatureColorHex = "",
    )
    viewModelScope.launch {
      dao.upsertBusiness(
        biz.copy(
          invoiceSettingsJson = BusinessConfigCodec.encodeInvoiceConfig(updated),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
    }
  }

  fun saveTermsTemplate(template: com.example.domain.TermsTemplateItem) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canManageBusinessSettings) {
      _snackbarMessage.value = "Only Admin/Owner can manage terms templates"
      return
    }
    val cur = BusinessConfigCodec.parseInvoiceConfig(biz.invoiceSettingsJson)
    val others = cur.termsTemplates.filterNot { it.id == template.id }.map { existing ->
      if (template.isDefault && existing.docType.equals(template.docType, ignoreCase = true)) {
        existing.copy(isDefault = false)
      } else existing
    }
    val nextList = (others + template).take(10)
    val encoded = BusinessConfigCodec.encodeInvoiceConfig(cur.copy(termsTemplates = nextList))
    if (encoded.length > 3850) {
      _snackbarMessage.value = "Templates are too long for cloud sync (limit ~3.8 KB). Shorten older clauses."
      return
    }
    viewModelScope.launch {
      dao.upsertBusiness(
        biz.copy(
          invoiceSettingsJson = encoded,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Terms template saved"
    }
  }

  fun deleteTermsTemplate(templateId: String) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canManageBusinessSettings) {
      _snackbarMessage.value = "Only Admin/Owner can manage terms templates"
      return
    }
    val cur = BusinessConfigCodec.parseInvoiceConfig(biz.invoiceSettingsJson)
    val nextList = cur.termsTemplates.filterNot { it.id == templateId }
    val encoded = BusinessConfigCodec.encodeInvoiceConfig(cur.copy(termsTemplates = nextList))
    viewModelScope.launch {
      dao.upsertBusiness(
        biz.copy(
          invoiceSettingsJson = encoded,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Template deleted (past invoices unchanged)"
    }
  }

  fun setDefaultTermsTemplate(templateId: String, docType: String) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canManageBusinessSettings) return
    val cur = BusinessConfigCodec.parseInvoiceConfig(biz.invoiceSettingsJson)
    val nextList = cur.termsTemplates.map { tpl ->
      if (tpl.docType.equals(docType, ignoreCase = true)) {
        tpl.copy(isDefault = tpl.id == templateId)
      } else tpl
    }
    val encoded = BusinessConfigCodec.encodeInvoiceConfig(cur.copy(termsTemplates = nextList))
    viewModelScope.launch {
      dao.upsertBusiness(
        biz.copy(
          invoiceSettingsJson = encoded,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Default ${if (docType == "QUOTATION") "quotation" else "invoice"} terms updated"
    }
  }

  fun updateInvoiceSettings(
    prefix: String,
    terms: String,
    showHsn: Boolean,
    showBank: Boolean,
    showSignature: Boolean,
    showFreeQty: Boolean,
    themeId: String,
    themeColorHex: String,
    invoiceSettingsJson: String? = null,
  ) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canManageBusinessSettings) {
      _snackbarMessage.value = "Only Admin/Owner can update invoice settings"
      return
    }
    val safeThemeId =
      if (com.example.domain.FeatureGate.isThemeAllowed(themeId, entitlementState.value)) {
        themeId
      } else {
        _snackbarMessage.value = "Selected PDF theme requires Karobar Plus — keeping your current theme."
        biz.selectedThemeId
      }
    viewModelScope.launch {
      prefs.setShowHsnOnInvoice(showHsn)
      prefs.setShowBankOnInvoice(showBank)
      prefs.setShowSignatureOnInvoice(showSignature)
      prefs.setShowFreeQtyColumn(showFreeQty)
      dao.upsertBusiness(
        biz.copy(
          invoicePrefix = prefix.trim().ifBlank { "INV" }.take(16),
          termsAndConditions = terms.trim().take(500),
          selectedThemeId = safeThemeId,
          themeColorHex = themeColorHex,
          invoiceSettingsJson = invoiceSettingsJson ?: biz.invoiceSettingsJson,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Invoice settings updated"
    }
  }

  fun updateCustomFieldsConfig(configJson: String) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canManageBusinessSettings) {
      _snackbarMessage.value = "Only Admin/Owner can update template settings"
      return
    }
    viewModelScope.launch {
      dao.upsertBusiness(
        biz.copy(
          customFieldsConfigJson = configJson.take(4000),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Party & Item settings saved"
    }
  }

  fun resetPinAfterRecovery() {
    val biz = activeBusiness.value ?: return
    viewModelScope.launch {
      prefs.setAppPinLockEnabled(false)
      dao.upsertBusiness(
        biz.copy(
          pinHash = "",
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      recordAuditInternal(biz.id, "RESET_PIN", "Business", biz.id, "App PIN reset via account verification")
      syncNow(silent = true)
      _snackbarMessage.value = "App PIN cleared"
    }
  }

  /** Registers an in-stock serial/IMEI number for an inventory item. */
  fun addItemSerial(itemId: String, serialNo: String) {
    val biz = activeBusiness.value ?: return
    val clean = serialNo.trim().uppercase()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      val existing = dao.getSerialByCode(itemId, clean)
      if (existing != null) {
        _snackbarMessage.value = "Serial $clean already exists"
        return@launch
      }
      val now = System.currentTimeMillis()
      dao.upsertItemSerial(
        ItemSerialEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
          businessId = biz.id,
          itemId = itemId,
          godownId = "",
          serialNo = clean.take(64),
          status = "IN_STOCK",
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Serial $clean added"
    }
  }

  /** Saves or edits a named secondary/delivery address for a party. */
  fun savePartyAddress(
    partyId: String,
    label: String,
    addressLine: String,
    city: String,
    stateCode: String,
    pincode: String,
    isDefault: Boolean,
    existingId: String? = null,
  ) {
    val biz = activeBusiness.value ?: return
    if (addressLine.isBlank()) return
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      dao.upsertPartyAddress(
        PartyAddressEntity(
          id = existingId ?: LekhaDao.newId(),
          userId = biz.userId,
          businessId = biz.id,
          partyId = partyId,
          label = label.trim().ifBlank { "Branch" }.take(60),
          addressLine = addressLine.trim().take(240),
          city = city.trim().take(60),
          stateCode = stateCode.take(2),
          pincode = pincode.trim().take(12),
          isDefault = isDefault,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = "Party address saved"
    }
  }

  fun deletePartyAddress(address: PartyAddressEntity) {
    viewModelScope.launch {
      dao.upsertPartyAddress(address.copy(deleted = true, syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = System.currentTimeMillis()))
      syncNow(silent = true)
    }
  }

  /** Saves or edits a sub-item / variant under a parent catalog item. */
  fun saveItemVariant(
    itemId: String,
    variantName: String,
    sku: String,
    barcodeValue: String,
    salePricePaise: Long,
    purchasePricePaise: Long,
    stockQtyMilli: Long,
    existingId: String? = null,
  ) {
    val biz = activeBusiness.value ?: return
    if (variantName.isBlank()) return
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val existing = existingId?.let { dao.getItemVariantById(it) }
      dao.upsertItemVariant(
        (existing ?: ItemVariantEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
          businessId = biz.id,
          itemId = itemId,
          variantName = variantName.trim().take(80),
        )).copy(
          variantName = variantName.trim().take(80),
          sku = sku.trim().take(40),
          barcodeValue = barcodeValue.trim().take(64),
          salePricePaise = salePricePaise.coerceAtLeast(0L),
          purchasePricePaise = purchasePricePaise.coerceAtLeast(0L),
          stockQtyMilli = stockQtyMilli.coerceAtLeast(0L),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = if (existing == null) "Variant '$variantName' added" else "Variant '$variantName' updated"
    }
  }

  /** Saves or updates a product batch entry (multi-batch inventory / FEFO). */
  fun saveItemBatch(
    itemId: String,
    batchNo: String,
    expiryMs: Long?,
    qtyMilli: Long,
    mrpPaise: Long,
    purchasePricePaise: Long,
    salePricePaise: Long,
    existingId: String? = null,
  ) {
    val biz = activeBusiness.value ?: return
    val cleanBatch = batchNo.trim().take(64)
    if (cleanBatch.isEmpty()) {
      _snackbarMessage.value = tr("Batch number is required", "बैच नंबर आवश्यक है", "બેચ નંબર જરૂરી છે", "Batch number zaroori hai")
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val existing = existingId?.let { dao.getItemBatchById(it) }
      dao.upsertItemBatch(
        (existing ?: ItemBatchEntity(
          id = LekhaDao.newId(),
          userId = biz.userId,
          businessId = biz.id,
          itemId = itemId,
          batchNo = cleanBatch,
        )).copy(
          batchNo = cleanBatch,
          expiryMs = expiryMs,
          qtyMilli = qtyMilli.coerceAtLeast(0L),
          mrpPaise = mrpPaise.coerceAtLeast(0L),
          purchasePricePaise = purchasePricePaise.coerceAtLeast(0L),
          salePricePaise = salePricePaise.coerceAtLeast(0L),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = tr("Batch '$cleanBatch' saved", "बैच '$cleanBatch' सेव हुआ", "બેચ '$cleanBatch' સાચવ્યો", "Batch '$cleanBatch' save hua")
    }
  }

  fun deleteItemBatch(batch: ItemBatchEntity) {
    viewModelScope.launch {
      dao.upsertItemBatch(
        batch.copy(
          deleted = true,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      syncNow(silent = true)
      _snackbarMessage.value = tr("Batch '${batch.batchNo}' removed", "बैच '${batch.batchNo}' हटाया गया", "બેચ '${batch.batchNo}' દૂર કર્યો", "Batch '${batch.batchNo}' hataya gaya")
    }
  }

  fun updateExpenseWithLines(
    existingExpense: ExpenseEntity,
    categoryName: String,
    partyName: String,
    paymentMode: String,
    accountId: String,
    flatAmountPaise: Long,
    gstRateBps: Int,
    notes: String,
    lines: List<Triple<String, Long, Long>>,
  ) {
    val biz = activeBusiness.value ?: return
    if (!activeStaffRole.value.canRecordPaymentsAndExpenses) {
      _snackbarMessage.value = "Current role cannot edit expenses"
      return
    }
    val computedFromLines = lines.sumOf { (_, q, r) -> computeExpenseLineAmountPaise(q, r) }
    val finalTotal = if (lines.isNotEmpty() && computedFromLines > 0L) computedFromLines else flatAmountPaise
    if (finalTotal <= 0L) {
      _snackbarMessage.value = "Enter expense amount"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val clampedBps = gstRateBps.coerceIn(0, 2800)
      val gstPaise = computeInclusiveGstPaise(finalTotal, clampedBps)
      val updatedExp =
        existingExpense.copy(
          categoryName = categoryName.trim().ifBlank { "General Expense" }.take(80),
          partyName = partyName.trim().take(120),
          paymentMode = paymentMode,
          accountId = accountId,
          amountPaise = finalTotal,
          gstPaise = gstPaise,
          gstRateBps = clampedBps,
          notes = notes.trim().take(500),
        )
      dao.updateExpenseAtomically(existingExpense, updatedExp)
      expenseLines.value.filter { it.expenseId == existingExpense.id && !it.deleted }.forEach { oldLine ->
        dao.upsertExpenseLine(oldLine.copy(deleted = true, syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now))
      }
      for ((lineName, qtyM, rateP) in lines) {
        if (lineName.isBlank()) continue
        dao.upsertExpenseLine(
          ExpenseLineEntity(
            id = LekhaDao.newId(),
            userId = biz.userId,
            businessId = biz.id,
            expenseId = existingExpense.id,
            itemName = lineName.trim().take(100),
            qtyMilli = qtyM,
            ratePaise = rateP,
            taxRateBps = clampedBps,
            amountPaise = computeExpenseLineAmountPaise(qtyM, rateP),
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Expense ${existingExpense.expenseNumber} updated"
    }
  }

  fun deleteItemVariant(variant: ItemVariantEntity) {
    viewModelScope.launch {
      dao.upsertItemVariant(variant.copy(deleted = true, syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = System.currentTimeMillis()))
      syncNow(silent = true)
    }
  }

  /** Records an expense with optional itemized line rows atomically. */
  fun saveExpenseWithLines(
    categoryName: String,
    partyName: String,
    paymentMode: String,
    accountId: String,
    flatAmountPaise: Long,
    gstRateBps: Int,
    notes: String,
    lines: List<Triple<String, Long, Long>>, // (itemName, qtyMilli, ratePaise)
  ) {
    val biz = activeBusiness.value ?: return
    val computedFromLines = lines.sumOf { (_, q, r) -> computeExpenseLineAmountPaise(q, r) }
    val finalTotal = if (lines.isNotEmpty() && computedFromLines > 0L) computedFromLines else flatAmountPaise
    if (finalTotal <= 0L) {
      _snackbarMessage.value = "Enter expense amount"
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val clampedBps = gstRateBps.coerceIn(0, 2800)
      val gstPaise = computeInclusiveGstPaise(finalTotal, clampedBps)
      val num = nextSequentialDocNumber("EXP", expenses.value.map { it.expenseNumber })
      val expId = LekhaDao.newId()
      dao.recordExpenseAtomically(
        ExpenseEntity(
          id = expId,
          userId = biz.userId,
          businessId = biz.id,
          expenseNumber = num,
          categoryName = categoryName.trim().ifBlank { "General Expense" }.take(80),
          partyName = partyName.trim().take(120),
          paymentMode = paymentMode,
          accountId = accountId,
          amountPaise = finalTotal,
          gstPaise = gstPaise,
          gstRateBps = clampedBps,
          notes = notes.trim().take(500),
          expenseDateMs = now,
        )
      )
      for ((lineName, qtyM, rateP) in lines) {
        if (lineName.isBlank()) continue
        val lineAmt = computeExpenseLineAmountPaise(qtyM, rateP)
        dao.upsertExpenseLine(
          ExpenseLineEntity(
            id = LekhaDao.newId(),
            userId = biz.userId,
            businessId = biz.id,
            expenseId = expId,
            itemName = lineName.trim().take(100),
            qtyMilli = qtyM,
            ratePaise = rateP,
            taxRateBps = clampedBps,
            amountPaise = lineAmt,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Expense $num saved"
    }
  }

  /** Adjusts cash/bank balance via delta entry (`AdjustBalanceBottomSheet` parity). */
  fun adjustCashBankBalance(account: BankAccountEntity, newBalancePaise: Long, notes: String) {
    val delta = newBalancePaise - account.currentBalancePaise
    if (delta == 0L) return
    val txnType = if (delta > 0L) "ADD" else "REDUCE"
    recordCashBankTxn(account.id, "", txnType, kotlin.math.abs(delta), notes.ifBlank { "Balance Adjustment" })
  }

  /** Links unlinked payments (blank `accountId`) to a selected Cash/Bank account and reconciles balance. */
  fun linkPaymentsToAccount(paymentIds: List<String>, targetAccountId: String) {
    if (paymentIds.isEmpty() || targetAccountId.isBlank()) return
    viewModelScope.launch {
      val acc = dao.getBankAccountById(targetAccountId) ?: return@launch
      var delta = 0L
      val now = System.currentTimeMillis()
      for (pid in paymentIds) {
        val pay = dao.getPaymentById(pid) ?: continue
        if (pay.accountId.isNotBlank() || pay.deleted || pay.chequeStatus != "CLEARED") continue
        dao.upsertPayment(pay.copy(accountId = acc.id, syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now))
        delta += if (pay.direction == "IN") pay.amountPaise else -pay.amountPaise
      }
      if (delta != 0L) {
        dao.upsertBankAccount(acc.copy(currentBalancePaise = acc.currentBalancePaise + delta, syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now))
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Linked ${paymentIds.size} payment(s) to ${acc.aliasName}"
    }
  }

  /** Updates custom voucher numbering prefix & starting seq per voucher type (`UpdatePrefixesFragment` parity). */
  fun saveVoucherPrefixRule(voucherType: VoucherType, prefix: String, nextSeq: Long) {
    val biz = activeBusiness.value ?: return
    val cleanPrefix = prefix.trim().ifBlank { voucherType.defaultPrefix }.take(16)
    val fy = currentFiscalYearLabel(biz.fyStartMonth)
    viewModelScope.launch {
      val seqId = "${biz.id}:${voucherType.code}:$fy"
      dao.upsertVoucherSequence(
        VoucherSequenceEntity(
          id = seqId,
          userId = biz.userId,
          businessId = biz.id,
          voucherType = voucherType.code,
          fiscalYear = fy,
          prefix = cleanPrefix,
          nextSeq = nextSeq.coerceAtLeast(1L),
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      )
      if (voucherType == VoucherType.SALES_INVOICE) {
        dao.upsertBusiness(
          biz.copy(
            invoicePrefix = cleanPrefix,
            nextInvoiceNumber = nextSeq.coerceAtLeast(1L),
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = System.currentTimeMillis(),
          )
        )
      }
      syncNow(silent = true)
      _snackbarMessage.value = "${voucherType.shortLabel} prefix updated to $cleanPrefix"
    }
  }

  /** Transfers multiple items atomically between two godowns (`BulkItemGodownTransferFragment` parity). */
  fun transferBulkGodownStock(transfers: List<Pair<String, Long>>, fromGodownId: String, toGodownId: String, remarks: String) {
    val biz = activeBusiness.value ?: return
    if (transfers.isEmpty() || fromGodownId == toGodownId) return
    viewModelScope.launch {
      var moved = 0
      for ((itemId, qtyM) in transfers) {
        if (qtyM > 0L) {
          dao.transferGodownStockAtomically(
            userId = biz.userId,
            businessId = biz.id,
            itemId = itemId,
            fromGodownId = fromGodownId,
            toGodownId = toGodownId,
            qtyMilli = qtyM,
            remarks = remarks.ifBlank { "Bulk Godown Transfer" },
          )
          moved++
        }
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Transferred $moved SKU(s) between godowns"
    }
  }

  /** Imports offline curated starter catalog templates (`OfflineProductLibrary`). */
  fun importStarterTemplates(templates: List<com.example.domain.StarterProductTemplate>) {
    val biz = activeBusiness.value ?: return
    if (templates.isEmpty()) return
    viewModelScope.launch {
      val existingNames = items.value.map { it.name.lowercase() }.toSet()
      val now = System.currentTimeMillis()
      var added = 0
      for (t in templates) {
        if (t.name.lowercase() in existingNames) continue
        dao.upsertItem(
          ItemEntity(
            id = LekhaDao.newId(),
            userId = biz.userId,
            businessId = biz.id,
            name = t.name,
            itemType = if (t.isService) "SERVICE" else "PRODUCT",
            hsnSac = t.hsnSac,
            unit = t.unit,
            salePricePaise = t.salePricePaise,
            purchasePricePaise = t.purchasePricePaise,
            taxRateBps = t.taxRateBps,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
        added++
      }
      syncNow(silent = true)
      _snackbarMessage.value = "Added $added catalog item(s) from Starter Library"
    }
  }

  private suspend fun recordAuditInternal(
    businessId: String,
    action: String,
    entityType: String,
    entityId: String,
    details: String,
  ) {
    val actor = activeStaffMember.value?.name ?: "Owner (Admin)"
    val staffId = activeStaffMember.value?.id.orEmpty()
    val ownerUid = activeBusiness.value?.userId ?: currentUserId
    dao.upsertAuditLog(
      AuditLogEntity(
        id = LekhaDao.newId(),
        userId = ownerUid,
        businessId = businessId,
        staffId = staffId,
        staffName = actor,
        action = action,
        entityType = entityType,
        entityId = entityId,
        summary = details.take(300),
      )
    )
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
