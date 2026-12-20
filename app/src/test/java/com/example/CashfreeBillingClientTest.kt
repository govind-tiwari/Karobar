package com.example

import com.example.billing.CashfreeBillingClient
import com.example.billing.CashfreeCheckoutBridge
import com.example.billing.CashfreeVerifyResult
import com.example.billing.ReferralActionResult
import com.example.billing.TrialStartResult
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CashfreeBillingClientTest {

  @Before
  @After
  fun resetBridge() {
    CashfreeCheckoutBridge.detach()
    CashfreeCheckoutBridge.clearPendingForTest()
  }

  @Test
  fun isConfigured_acceptsOnlyNonBlankHttpsUrl() {
    assertFalse(CashfreeBillingClient("").isConfigured)
    assertFalse(CashfreeBillingClient("   ").isConfigured)
    assertFalse(CashfreeBillingClient("http://karobarpay.whishpertales.store").isConfigured)
    assertTrue(CashfreeBillingClient("https://karobarpay.whishpertales.store").isConfigured)
    assertTrue(CashfreeBillingClient("  HTTPS://karobarpay.whishpertales.store/  ").isConfigured)
  }

  @Test
  fun checkoutBridge_buffersVerifyWhenDetachedAndFlushesOnceOnAttach() {
    CashfreeCheckoutBridge.detach()
    CashfreeCheckoutBridge.dispatchVerify("kb_order_buffered_1")

    val received = mutableListOf<String>()
    CashfreeCheckoutBridge.attach(
      onVerifyOrder = { received.add(it) },
      onFailureOrder = { _, _ -> },
    )
    assertEquals(listOf("kb_order_buffered_1"), received)

    // Re-attaching must NOT replay the already-flushed orderId.
    val secondReceived = mutableListOf<String>()
    CashfreeCheckoutBridge.attach(
      onVerifyOrder = { secondReceived.add(it) },
      onFailureOrder = { _, _ -> },
    )
    assertTrue(secondReceived.isEmpty())
  }

  @Test
  fun checkoutBridge_buffersFailureWhenDetachedAndFlushesOnceOnAttach() {
    CashfreeCheckoutBridge.detach()
    CashfreeCheckoutBridge.dispatchFailureMessage("kb_order_fail_1", "Bank declined")

    val failures = mutableListOf<Pair<String?, String>>()
    CashfreeCheckoutBridge.attach(
      onVerifyOrder = {},
      onFailureOrder = { orderId, msg -> failures.add(orderId to msg) },
    )
    assertEquals(listOf("kb_order_fail_1" to "Bank declined"), failures)

    // Blank/null error falls back to default message.
    CashfreeCheckoutBridge.detach()
    CashfreeCheckoutBridge.dispatchFailure(errorResponse = null, orderId = "kb_order_fail_2")

    var fallbackOrderId: String? = null
    var fallbackMessage = ""
    CashfreeCheckoutBridge.attach(
      onVerifyOrder = {},
      onFailureOrder = { orderId, msg ->
        fallbackOrderId = orderId
        fallbackMessage = msg
      },
    )
    assertEquals("kb_order_fail_2", fallbackOrderId)
    assertEquals("Payment was cancelled or could not be completed.", fallbackMessage)
  }

  @Test
  fun checkoutBridge_deliversImmediatelyWhenAttached() {
    var verifiedOrderId: String? = null
    var failedPair: Pair<String?, String>? = null
    CashfreeCheckoutBridge.attach(
      onVerifyOrder = { verifiedOrderId = it },
      onFailureOrder = { id, msg -> failedPair = id to msg },
    )

    CashfreeCheckoutBridge.dispatchVerify("kb_live_1")
    assertEquals("kb_live_1", verifiedOrderId)
    assertNull(failedPair)

    CashfreeCheckoutBridge.dispatchFailureMessage("kb_live_2", "Cancelled by user")
    assertEquals("kb_live_2" to "Cancelled by user", failedPair)
  }

  @Test
  fun verifyResult_parsesFieldsIncludingReasonAndAppliesSafeDefaults() {
    val json = JSONObject().apply {
      put("orderId", "kb_123")
      put("orderStatus", "PAID")
      put("fulfilled", false)
      put("planTier", "")
      put("expiresAtMs", 0L)
      put("reason", "founder_already_used")
    }
    val parsed = CashfreeBillingClient.parseVerifyResult(json, "kb_fallback")
    assertEquals(
      CashfreeVerifyResult(
        orderId = "kb_123",
        orderStatus = "PAID",
        fulfilled = false,
        planTier = "",
        expiresAtMs = 0L,
        reason = "founder_already_used",
      ),
      parsed,
    )

    val defaulted = CashfreeBillingClient.parseVerifyResult(null, "kb_fallback")
    assertEquals(
      CashfreeVerifyResult(
        orderId = "kb_fallback",
        orderStatus = "ACTIVE",
        fulfilled = false,
        planTier = "",
        expiresAtMs = 0L,
        reason = "",
      ),
      defaulted,
    )
  }

  @Test
  fun parseTrialStartResult_handlesStartedConflictAndMalformedDefaults() {
    val startedJson = JSONObject().apply {
      put("started", true)
      put("alreadyUsed", false)
      put("trialUsed", true)
      put("trialEndsAtMs", 1_800_000_000_000L)
    }
    assertEquals(
      TrialStartResult(
        started = true,
        alreadyUsed = false,
        trialUsed = true,
        trialEndsAtMs = 1_800_000_000_000L,
        message = "",
      ),
      CashfreeBillingClient.parseTrialStartResult(startedJson, 200),
    )

    val conflictJson = JSONObject().apply {
      put("error", "14-day free trial has already been used on this account.")
      put("alreadyUsed", true)
      put("trialUsed", true)
      put("trialEndsAtMs", 1_750_000_000_000L)
    }
    assertEquals(
      TrialStartResult(
        started = false,
        alreadyUsed = true,
        trialUsed = true,
        trialEndsAtMs = 1_750_000_000_000L,
        message = "14-day free trial has already been used on this account.",
      ),
      CashfreeBillingClient.parseTrialStartResult(conflictJson, 409),
    )

    assertEquals(
      TrialStartResult(
        started = false,
        alreadyUsed = false,
        trialUsed = false,
        trialEndsAtMs = 0L,
        message = "",
      ),
      CashfreeBillingClient.parseTrialStartResult(null, 200),
    )

    assertEquals(
      TrialStartResult(
        started = false,
        alreadyUsed = true,
        trialUsed = true,
        trialEndsAtMs = 0L,
        message = "14-day free trial has already been used on this account.",
      ),
      CashfreeBillingClient.parseTrialStartResult(null, 409),
    )

    assertEquals(
      TrialStartResult(
        started = false,
        alreadyUsed = false,
        trialUsed = false,
        trialEndsAtMs = 0L,
        message = "",
      ),
      CashfreeBillingClient.parseTrialStartResult(JSONObject(), 200),
    )
  }

  @Test
  fun parseReferralResult_handlesRewardedAlreadyRewardedErrorsAndDefaults() {
    val rewardedJson = JSONObject().apply {
      put("rewarded", true)
      put("alreadyRewarded", false)
      put("bonusDays", 30)
      put("reason", "")
    }
    assertEquals(
      ReferralActionResult(
        ok = true,
        rewarded = true,
        alreadyRewarded = false,
        bonusDays = 30,
        reason = "",
        message = "",
      ),
      CashfreeBillingClient.parseReferralResult(rewardedJson, ok = true),
    )

    val errorJson = JSONObject().apply {
      put("error", "You cannot use your own referral code.")
      put("reason", "self_referral")
    }
    assertEquals(
      ReferralActionResult(
        ok = false,
        rewarded = false,
        alreadyRewarded = false,
        bonusDays = 0,
        reason = "self_referral",
        message = "You cannot use your own referral code.",
      ),
      CashfreeBillingClient.parseReferralResult(errorJson, ok = false),
    )

    val alreadyJson = JSONObject().apply {
      put("rewarded", true)
      put("alreadyRewarded", true)
    }
    assertEquals(
      ReferralActionResult(
        ok = true,
        rewarded = true,
        alreadyRewarded = true,
        bonusDays = 0,
        reason = "",
        message = "",
      ),
      CashfreeBillingClient.parseReferralResult(alreadyJson, ok = true),
    )

    assertEquals(
      ReferralActionResult(
        ok = false,
        rewarded = false,
        alreadyRewarded = false,
        bonusDays = 0,
        reason = "",
        message = "",
      ),
      CashfreeBillingClient.parseReferralResult(null, ok = false),
    )
  }
}
