package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lekhabill_prefs")

class UserPreferences(context: Context) {
  private val appContext = context.applicationContext

  private fun activeBusinessKey(userId: String) = stringPreferencesKey("active_business_$userId")
  private fun lastSyncKey(userId: String) = longPreferencesKey("last_sync_$userId")
  private val themeModeKey = stringPreferencesKey("theme_mode")
  private val appLanguageKey = stringPreferencesKey("app_language")
  private val biometricLockKey = booleanPreferencesKey("biometric_lock")
  private val cachedFxRatesKey = stringPreferencesKey("cached_fx_rates_json")
  private val printerMacKey = stringPreferencesKey("printer_mac")
  private val thermalWidthKey = intPreferencesKey("thermal_width_mm")

  fun activeBusinessId(userId: String): Flow<String?> =
    appContext.dataStore.data.map { prefs -> prefs[activeBusinessKey(userId)] }

  /** Clears every stored preference. Used after account deletion. */
  suspend fun clearAll() {
    appContext.dataStore.edit { prefs -> prefs.clear() }
  }

  suspend fun setActiveBusinessId(userId: String, businessId: String) {
    appContext.dataStore.edit { prefs -> prefs[activeBusinessKey(userId)] = businessId }
  }

  fun lastSyncMs(userId: String): Flow<Long> =
    appContext.dataStore.data.map { prefs -> prefs[lastSyncKey(userId)] ?: 0L }

  suspend fun setLastSyncMs(userId: String, timestampMs: Long) {
    appContext.dataStore.edit { prefs -> prefs[lastSyncKey(userId)] = timestampMs }
  }

  val themeMode: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[themeModeKey] ?: "LIGHT" }

  suspend fun setThemeMode(mode: String) {
    appContext.dataStore.edit { prefs -> prefs[themeModeKey] = mode }
  }

  val appLanguage: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[appLanguageKey] ?: "en" }

  suspend fun setAppLanguage(lang: String) {
    appContext.dataStore.edit { prefs -> prefs[appLanguageKey] = lang }
  }

  val biometricLockEnabled: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[biometricLockKey] ?: false }

  suspend fun setBiometricLockEnabled(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[biometricLockKey] = enabled }
  }

  val cachedFxRatesJson: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[cachedFxRatesKey] ?: "" }

  suspend fun setCachedFxRatesJson(json: String) {
    appContext.dataStore.edit { prefs -> prefs[cachedFxRatesKey] = json }
  }

  val printerMac: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[printerMacKey] ?: "" }

  suspend fun setPrinterMac(mac: String) {
    appContext.dataStore.edit { prefs -> prefs[printerMacKey] = mac }
  }

  private fun activeStaffKey(businessId: String) = stringPreferencesKey("active_staff_$businessId")
  private val appPinLockKey = booleanPreferencesKey("app_pin_lock")
  private val overdueAlertsKey = booleanPreferencesKey("overdue_alerts_enabled")
  private val dailySummaryKey = booleanPreferencesKey("daily_summary_enabled")
  private val staffReminderKey = booleanPreferencesKey("staff_attendance_reminder")
  private val showHsnOnInvoiceKey = booleanPreferencesKey("show_hsn_on_invoice")
  private val showBankOnInvoiceKey = booleanPreferencesKey("show_bank_on_invoice")
  private val showSignatureOnInvoiceKey = booleanPreferencesKey("show_signature_on_invoice")
  private val showFreeQtyKey = booleanPreferencesKey("show_free_qty_col")
  private val planTierKey = stringPreferencesKey("sub_plan_tier")
  private val billingCycleKey = stringPreferencesKey("sub_billing_cycle")
  private val planExpiresAtKey = longPreferencesKey("sub_expires_at_ms")
  private val trialUsedKey = booleanPreferencesKey("sub_trial_used")
  private val trialEndsAtKey = longPreferencesKey("sub_trial_ends_at_ms")
  private val founderUsedKey = booleanPreferencesKey("sub_founder_used")
  private val referralBonusDaysKey = intPreferencesKey("sub_referral_bonus_days")
  private val referralCountKey = intPreferencesKey("sub_referral_count")
  private val lastPaymentUtrKey = stringPreferencesKey("sub_last_payment_utr")
  private val billingEnforcementKey = booleanPreferencesKey("sub_billing_enforcement")
  private val sharedBillCountKey = intPreferencesKey("sub_shared_bill_count")
  private val lastDailySummaryDayKey = stringPreferencesKey("last_daily_summary_day")
  private val lastStaffReminderDayKey = stringPreferencesKey("last_staff_reminder_day")
  private val lastSubExpiryAlertDayKey = stringPreferencesKey("last_sub_expiry_alert_day")
  private val trialNudgeShownKey = booleanPreferencesKey("sub_trial_nudge_shown")
  private val lastCashfreeOrderIdKey = stringPreferencesKey("sub_last_cashfree_order_id")
  private val lastReceiptPhoneKey = stringPreferencesKey("sub_last_receipt_phone")

  val thermalWidthMm: Flow<Int> =
    appContext.dataStore.data.map { prefs -> prefs[thermalWidthKey] ?: 80 }

  suspend fun setThermalWidthMm(mm: Int) {
    appContext.dataStore.edit { prefs -> prefs[thermalWidthKey] = mm }
  }

  val appPinLockEnabled: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[appPinLockKey] ?: false }

  suspend fun setAppPinLockEnabled(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[appPinLockKey] = enabled }
  }

  fun activeStaffId(businessId: String): Flow<String?> =
    appContext.dataStore.data.map { prefs -> prefs[activeStaffKey(businessId)] }

  suspend fun setActiveStaffId(businessId: String, staffId: String?) {
    appContext.dataStore.edit { prefs ->
      if (staffId.isNullOrBlank()) prefs.remove(activeStaffKey(businessId))
      else prefs[activeStaffKey(businessId)] = staffId
    }
  }

  val overdueAlertsEnabled: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[overdueAlertsKey] ?: true }

  suspend fun setOverdueAlertsEnabled(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[overdueAlertsKey] = enabled }
  }

  val dailySummaryEnabled: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[dailySummaryKey] ?: true }

  suspend fun setDailySummaryEnabled(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[dailySummaryKey] = enabled }
  }

  val staffReminderEnabled: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[staffReminderKey] ?: false }

  suspend fun setStaffReminderEnabled(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[staffReminderKey] = enabled }
  }

  val lastDailySummaryDay: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[lastDailySummaryDayKey] ?: "" }

  suspend fun getLastDailySummaryDay(): String = lastDailySummaryDay.first()

  suspend fun setLastDailySummaryDay(day: String) {
    appContext.dataStore.edit { prefs -> prefs[lastDailySummaryDayKey] = day }
  }

  val lastStaffReminderDay: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[lastStaffReminderDayKey] ?: "" }

  suspend fun getLastStaffReminderDay(): String = lastStaffReminderDay.first()

  suspend fun setLastStaffReminderDay(day: String) {
    appContext.dataStore.edit { prefs -> prefs[lastStaffReminderDayKey] = day }
  }

  val lastSubExpiryAlertDay: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[lastSubExpiryAlertDayKey] ?: "" }

  suspend fun getLastSubExpiryAlertDay(): String = lastSubExpiryAlertDay.first()

  suspend fun setLastSubExpiryAlertDay(day: String) {
    appContext.dataStore.edit { prefs -> prefs[lastSubExpiryAlertDayKey] = day }
  }

  val showHsnOnInvoice: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[showHsnOnInvoiceKey] ?: true }

  suspend fun setShowHsnOnInvoice(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[showHsnOnInvoiceKey] = enabled }
  }

  val showBankOnInvoice: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[showBankOnInvoiceKey] ?: true }

  suspend fun setShowBankOnInvoice(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[showBankOnInvoiceKey] = enabled }
  }

  val showSignatureOnInvoice: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[showSignatureOnInvoiceKey] ?: true }

  suspend fun setShowSignatureOnInvoice(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[showSignatureOnInvoiceKey] = enabled }
  }

  val showFreeQtyColumn: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[showFreeQtyKey] ?: false }

  suspend fun setShowFreeQtyColumn(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[showFreeQtyKey] = enabled }
  }

  val entitlementState: Flow<com.example.domain.EntitlementState> =
    appContext.dataStore.data.map { prefs ->
      com.example.domain.EntitlementState(
        planTier = com.example.domain.PlanTier.fromCode(prefs[planTierKey]),
        billingCycle = com.example.domain.BillingCycle.fromId(prefs[billingCycleKey]),
        expiresAtMs = prefs[planExpiresAtKey] ?: 0L,
        trialUsed = prefs[trialUsedKey] ?: false,
        trialEndsAtMs = prefs[trialEndsAtKey] ?: 0L,
        founderUsed = prefs[founderUsedKey] ?: false,
        referralBonusDays = prefs[referralBonusDaysKey] ?: 0,
        referralCount = prefs[referralCountKey] ?: 0,
        lastPaymentUtr = prefs[lastPaymentUtrKey] ?: "",
        billingEnforcementEnabled = prefs[billingEnforcementKey] ?: com.example.domain.KarobarBillingConfig.DEFAULT_ENFORCEMENT_ENABLED,
      )
    }

  suspend fun saveLocalSubscription(
    tier: com.example.domain.PlanTier,
    cycle: com.example.domain.BillingCycle,
    expiresAtMs: Long,
    utr: String = "",
    markFounderUsed: Boolean = false,
  ) {
    appContext.dataStore.edit { prefs ->
      prefs[planTierKey] = tier.name
      prefs[billingCycleKey] = cycle.id
      prefs[planExpiresAtKey] = expiresAtMs
      if (utr.isNotBlank()) prefs[lastPaymentUtrKey] = utr.trim().take(48)
      if (markFounderUsed) prefs[founderUsedKey] = true
    }
  }

  suspend fun applyRemoteEntitlement(state: com.example.domain.EntitlementState) {
    appContext.dataStore.edit { prefs ->
      prefs[planTierKey] = state.planTier.name
      prefs[billingCycleKey] = state.billingCycle.id
      prefs[planExpiresAtKey] = state.expiresAtMs
      // Preserve an active local trial when the remote document hasn't tracked trials yet.
      val keepLocalTrial = !state.trialUsed && state.trialEndsAtMs == 0L && (prefs[trialUsedKey] ?: false)
      if (!keepLocalTrial) {
        prefs[trialUsedKey] = state.trialUsed
        prefs[trialEndsAtKey] = state.trialEndsAtMs
      }
      prefs[founderUsedKey] = state.founderUsed
      prefs[referralBonusDaysKey] = state.referralBonusDays
      prefs[referralCountKey] = state.referralCount
      prefs[lastPaymentUtrKey] = state.lastPaymentUtr
      prefs[billingEnforcementKey] = state.billingEnforcementEnabled
    }
  }

  val lastCashfreeOrderId: Flow<String?> =
    appContext.dataStore.data.map { prefs -> prefs[lastCashfreeOrderIdKey]?.takeIf { it.isNotBlank() } }

  suspend fun setLastCashfreeOrderId(orderId: String?) {
    appContext.dataStore.edit { prefs ->
      if (orderId.isNullOrBlank()) prefs.remove(lastCashfreeOrderIdKey)
      else prefs[lastCashfreeOrderIdKey] = orderId.trim().take(64)
    }
  }

  val lastReceiptPhone: Flow<String> =
    appContext.dataStore.data.map { prefs -> prefs[lastReceiptPhoneKey].orEmpty() }

  suspend fun setLastReceiptPhone(phone: String) {
    val clean = phone.filter { it.isDigit() }.let {
      if (it.length == 12 && it.startsWith("91")) it.drop(2) else it.take(10)
    }
    if (clean.length != 10) return
    appContext.dataStore.edit { prefs ->
      prefs[lastReceiptPhoneKey] = clean
    }
  }

  suspend fun startLocalTrial(endsAtMs: Long) {
    appContext.dataStore.edit { prefs ->
      prefs[trialUsedKey] = true
      prefs[trialEndsAtKey] = endsAtMs
    }
  }

  suspend fun setLocalTrialEndsAt(endsAtMs: Long, trialUsed: Boolean = true) {
    appContext.dataStore.edit { prefs ->
      prefs[trialUsedKey] = trialUsed
      prefs[trialEndsAtKey] = endsAtMs
    }
  }

  suspend fun grantReferralBonus(bonusDays: Int) {
    appContext.dataStore.edit { prefs ->
      val currentDays = prefs[referralBonusDaysKey] ?: 0
      val currentCount = prefs[referralCountKey] ?: 0
      val currentExpires = prefs[planExpiresAtKey] ?: 0L
      val now = System.currentTimeMillis()
      val base = maxOf(currentExpires, now)
      val addedMs = bonusDays * 86_400_000L
      prefs[referralBonusDaysKey] = currentDays + bonusDays
      prefs[referralCountKey] = currentCount + 1
      if (com.example.domain.PlanTier.fromCode(prefs[planTierKey]) == com.example.domain.PlanTier.FREE) {
        prefs[planTierKey] = com.example.domain.PlanTier.PLUS.name
        prefs[billingCycleKey] = com.example.domain.BillingCycle.MONTHLY.id
      }
      prefs[planExpiresAtKey] = base + addedMs
    }
  }

  suspend fun setBillingEnforcementEnabled(enabled: Boolean) {
    appContext.dataStore.edit { prefs -> prefs[billingEnforcementKey] = enabled }
  }

  suspend fun resetLocalEntitlementToFree() {
    appContext.dataStore.edit { prefs ->
      prefs[planTierKey] = com.example.domain.PlanTier.FREE.name
      prefs[billingCycleKey] = com.example.domain.BillingCycle.ANNUAL.id
      prefs[planExpiresAtKey] = 0L
      prefs[trialUsedKey] = false
      prefs[trialEndsAtKey] = 0L
      prefs[founderUsedKey] = false
      prefs[lastPaymentUtrKey] = ""
    }
  }

  val sharedBillCount: Flow<Int> =
    appContext.dataStore.data.map { prefs -> prefs[sharedBillCountKey] ?: 0 }

  val trialNudgeShown: Flow<Boolean> =
    appContext.dataStore.data.map { prefs -> prefs[trialNudgeShownKey] ?: false }

  suspend fun incrementSharedBillAndCheckNudge(): Boolean {
    var shouldNudge = false
    appContext.dataStore.edit { prefs ->
      val next = (prefs[sharedBillCountKey] ?: 0) + 1
      prefs[sharedBillCountKey] = next
      val alreadyShown = prefs[trialNudgeShownKey] ?: false
      val trialUsed = prefs[trialUsedKey] ?: false
      if (next >= 3 && !alreadyShown && !trialUsed) {
        prefs[trialNudgeShownKey] = true
        shouldNudge = true
      }
    }
    return shouldNudge
  }
}
