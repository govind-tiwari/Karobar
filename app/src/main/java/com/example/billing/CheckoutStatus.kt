package com.example.billing

import com.example.domain.BillingCycle
import com.example.domain.PlanTier

/**
 * Checkout UI state. The Play build ships without any payment SDK or
 * checkout; this type only remains so legacy pricing UI compiles while
 * unreachable. No order can ever be created from the shipped app.
 */
sealed interface CashfreeCheckoutStatus {
  data object Idle : CashfreeCheckoutStatus
  data class CreatingOrder(val tier: PlanTier, val cycle: BillingCycle) : CashfreeCheckoutStatus
  data class OpeningCheckout(val orderId: String, val tier: PlanTier, val cycle: BillingCycle) : CashfreeCheckoutStatus
  data class Verifying(val orderId: String) : CashfreeCheckoutStatus
  data class Activated(val orderId: String, val planTier: PlanTier, val expiresAtMs: Long) : CashfreeCheckoutStatus
  data class Pending(val orderId: String, val message: String) : CashfreeCheckoutStatus
  data class Failed(val orderId: String?, val message: String) : CashfreeCheckoutStatus
}
