package com.example.billing

import androidx.activity.ComponentActivity
import com.cashfree.pg.api.CFPaymentGatewayService
import com.cashfree.pg.core.api.CFSession
import com.cashfree.pg.core.api.callback.CFCheckoutResponseCallback
import com.cashfree.pg.core.api.exception.CFException
import com.cashfree.pg.core.api.utils.CFErrorResponse
import com.cashfree.pg.core.api.webcheckout.CFWebCheckoutPayment
import com.example.BuildConfig
import com.example.domain.BillingCycle
import com.example.domain.PlanTier
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class CashfreeOrderSession(
  val orderId: String,
  val paymentSessionId: String,
  val environment: String,
  val amountInr: Int,
)

data class CashfreeVerifyResult(
  val orderId: String,
  val orderStatus: String,
  val fulfilled: Boolean,
  val planTier: String,
  val expiresAtMs: Long,
  val reason: String = "",
)

data class TrialStartResult(
  val started: Boolean,
  val alreadyUsed: Boolean,
  val trialUsed: Boolean,
  val trialEndsAtMs: Long,
  val message: String = "",
)

data class ReferralActionResult(
  val ok: Boolean,
  val rewarded: Boolean = false,
  val alreadyRewarded: Boolean = false,
  val bonusDays: Int = 0,
  val reason: String = "",
  val message: String = "",
)

sealed interface CashfreeCheckoutStatus {
  data object Idle : CashfreeCheckoutStatus
  data class CreatingOrder(val tier: PlanTier, val cycle: BillingCycle) : CashfreeCheckoutStatus
  data class OpeningCheckout(val orderId: String, val tier: PlanTier, val cycle: BillingCycle) : CashfreeCheckoutStatus
  data class Verifying(val orderId: String) : CashfreeCheckoutStatus
  data class Activated(val orderId: String, val planTier: PlanTier, val expiresAtMs: Long) : CashfreeCheckoutStatus
  data class Pending(val orderId: String, val message: String) : CashfreeCheckoutStatus
  data class Failed(val orderId: String?, val message: String) : CashfreeCheckoutStatus
}

/**
 * Decouples Activity-scoped Cashfree SDK callbacks from Compose/ViewModel without leaking Activities.
 * Buffers pending results across process-death/detach windows and flushes immediately on [attach].
 * Always triggers server-side verification — never unlocks entitlements from client callback alone.
 */
object CashfreeCheckoutBridge {
  private val lock = Any()
  private var onVerify: ((String) -> Unit)? = null
  private var onFailure: ((String?, String) -> Unit)? = null
  private var pendingVerifyOrderId: String? = null
  private var pendingFailure: Pair<String?, String>? = null

  fun attach(
    onVerifyOrder: (String) -> Unit,
    onFailureOrder: (String?, String) -> Unit,
  ) {
    val verifyToFlush: String?
    val failureToFlush: Pair<String?, String>?
    synchronized(lock) {
      onVerify = onVerifyOrder
      onFailure = onFailureOrder
      verifyToFlush = pendingVerifyOrderId
      failureToFlush = pendingFailure
      pendingVerifyOrderId = null
      pendingFailure = null
    }
    verifyToFlush?.let { onVerifyOrder(it) }
    failureToFlush?.let { (orderId, msg) -> onFailureOrder(orderId, msg) }
  }

  fun detach() {
    synchronized(lock) {
      onVerify = null
      onFailure = null
    }
  }

  fun dispatchVerify(orderId: String) {
    val callback = synchronized(lock) {
      val cb = onVerify
      if (cb == null) {
        pendingVerifyOrderId = orderId
        pendingFailure = null
      }
      cb
    }
    callback?.invoke(orderId)
  }

  fun dispatchFailure(errorResponse: CFErrorResponse?, orderId: String?) {
    val msg = errorResponse?.message?.takeIf { it.isNotBlank() }
      ?: "Payment was cancelled or could not be completed."
    dispatchFailureMessage(orderId, msg)
  }

  fun dispatchFailureMessage(orderId: String?, message: String) {
    val msg = message.takeIf { it.isNotBlank() }
      ?: "Payment was cancelled or could not be completed."
    val callback = synchronized(lock) {
      val cb = onFailure
      if (cb == null) {
        pendingFailure = orderId to msg
        pendingVerifyOrderId = null
      }
      cb
    }
    callback?.invoke(orderId, msg)
  }

  internal fun clearPendingForTest() {
    synchronized(lock) {
      pendingVerifyOrderId = null
      pendingFailure = null
    }
  }
}

class CashfreeBillingClient(
  private val backendBaseUrl: String = BuildConfig.CASHFREE_BACKEND_URL,
) {
  private val jsonMedia = "application/json; charset=utf-8".toMediaType()
  private val http = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(25, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .build()

  val isConfigured: Boolean
    get() = backendBaseUrl.trim().isNotBlank() &&
      backendBaseUrl.trim().startsWith("https://", ignoreCase = true)

  private suspend fun fetchFirebaseIdToken(forceRefresh: Boolean = false): String {
    val user = FirebaseAuth.getInstance().currentUser
      ?: throw IllegalStateException("Please sign in with Google before purchasing a plan.")
    val result = user.getIdToken(forceRefresh).await()
    return result.token?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Could not verify your login session. Please try again.")
  }

  private suspend fun executeAuthedPost(
    path: String,
    jsonBody: String,
  ): Pair<Int, String> {
    var idToken = fetchFirebaseIdToken(forceRefresh = false)
    repeat(2) { attempt ->
      val req = Request.Builder()
        .url("${backendBaseUrl.trimEnd('/')}$path")
        .header("Authorization", "Bearer $idToken")
        .header("Content-Type", "application/json")
        .post(jsonBody.toRequestBody(jsonMedia))
        .build()
      val (code, raw) = http.newCall(req).execute().use { res ->
        res.code to (res.body?.string().orEmpty())
      }
      if (code == 401 && attempt == 0) {
        idToken = fetchFirebaseIdToken(forceRefresh = true)
      } else {
        return code to raw
      }
    }
    throw IllegalStateException("Could not verify your login session. Please sign in again.")
  }

  suspend fun createOrder(
    tier: PlanTier,
    cycle: BillingCycle,
    customerPhone: String,
    customerEmail: String,
    customerName: String,
  ): Result<CashfreeOrderSession> = withContext(Dispatchers.IO) {
    runCatching {
      check(isConfigured) {
        "Cashfree payment server is not configured yet. Deploy backend/cashfree-worker and set CASHFREE_BACKEND_URL."
      }
      val payload = JSONObject().apply {
        put("planTier", tier.name)
        put("billingCycle", cycle.id)
        put("customerPhone", customerPhone)
        if (customerEmail.isNotBlank()) put("customerEmail", customerEmail)
        if (customerName.isNotBlank()) put("customerName", customerName)
      }
      val (code, raw) = executeAuthedPost("/create-order", payload.toString())
      val json = runCatching { JSONObject(raw) }.getOrNull()
      if (code !in 200..299) {
        throw IllegalStateException(
          json?.optString("error")?.takeIf { it.isNotBlank() }
            ?: "Unable to start payment (HTTP $code).",
        )
      }
      val orderId = json?.optString("orderId").orEmpty()
      val sessionId = json?.optString("paymentSessionId").orEmpty()
      check(orderId.isNotBlank() && sessionId.isNotBlank()) {
        "Invalid order response from payment server."
      }
      CashfreeOrderSession(
        orderId = orderId,
        paymentSessionId = sessionId,
        environment = json?.optString("environment", "SANDBOX").orEmpty().ifBlank { "SANDBOX" },
        amountInr = json?.optInt("amountInr", 0) ?: 0,
      )
    }
  }

  suspend fun verifyOrder(orderId: String): Result<CashfreeVerifyResult> = withContext(Dispatchers.IO) {
    runCatching {
      check(isConfigured) { "Cashfree payment server is not configured yet." }
      val payload = JSONObject().apply { put("orderId", orderId) }
      val (code, raw) = executeAuthedPost("/verify-order", payload.toString())
      val json = runCatching { JSONObject(raw) }.getOrNull()
      if (code !in 200..299) {
        throw IllegalStateException(
          json?.optString("error")?.takeIf { it.isNotBlank() }
            ?: "Could not verify payment status (HTTP $code).",
        )
      }
      parseVerifyResult(json, orderId)
    }
  }

  suspend fun startServerTrial(): Result<TrialStartResult> = withContext(Dispatchers.IO) {
    runCatching {
      check(isConfigured) { "Trial server is not configured yet." }
      val idToken = fetchFirebaseIdToken()
      val req = Request.Builder()
        .url("${backendBaseUrl.trimEnd('/')}/start-trial")
        .header("Authorization", "Bearer $idToken")
        .header("Content-Type", "application/json")
        .post("{}".toRequestBody(jsonMedia))
        .build()

      http.newCall(req).execute().use { res ->
        val raw = res.body?.string().orEmpty()
        val json = runCatching { JSONObject(raw) }.getOrNull()
        if (res.isSuccessful || res.code == 409) {
          parseTrialStartResult(json, res.code)
        } else {
          throw IllegalStateException(
            json?.optString("error")?.takeIf { it.isNotBlank() }
              ?: "Could not start free trial (HTTP ${res.code}).",
          )
        }
      }
    }
  }

  suspend fun registerReferral(
    myCode: String,
    referredByCode: String = "",
  ): Result<ReferralActionResult> = withContext(Dispatchers.IO) {
    runCatching {
      check(isConfigured) { "Referral server is not configured yet." }
      val idToken = fetchFirebaseIdToken()
      val payload = JSONObject().apply {
        put("myCode", myCode)
        if (referredByCode.isNotBlank()) put("referredByCode", referredByCode)
      }
      val req = Request.Builder()
        .url("${backendBaseUrl.trimEnd('/')}/register-referral")
        .header("Authorization", "Bearer $idToken")
        .header("Content-Type", "application/json")
        .post(payload.toString().toRequestBody(jsonMedia))
        .build()

      http.newCall(req).execute().use { res ->
        val raw = res.body?.string().orEmpty()
        val json = runCatching { JSONObject(raw) }.getOrNull()
        if (res.isSuccessful || res.code in setOf(400, 404, 409)) {
          parseReferralResult(json, res.isSuccessful)
        } else {
          throw IllegalStateException(
            json?.optString("error")?.takeIf { it.isNotBlank() }
              ?: "Could not register referral code (HTTP ${res.code}).",
          )
        }
      }
    }
  }

  suspend fun claimReferralReward(billCount: Int): Result<ReferralActionResult> = withContext(Dispatchers.IO) {
    runCatching {
      check(isConfigured) { "Referral server is not configured yet." }
      val idToken = fetchFirebaseIdToken()
      val payload = JSONObject().apply { put("billCount", billCount) }
      val req = Request.Builder()
        .url("${backendBaseUrl.trimEnd('/')}/claim-referral-reward")
        .header("Authorization", "Bearer $idToken")
        .header("Content-Type", "application/json")
        .post(payload.toString().toRequestBody(jsonMedia))
        .build()

      http.newCall(req).execute().use { res ->
        val raw = res.body?.string().orEmpty()
        val json = runCatching { JSONObject(raw) }.getOrNull()
        if (res.isSuccessful || res.code == 409) {
          parseReferralResult(json, res.isSuccessful)
        } else {
          throw IllegalStateException(
            json?.optString("error")?.takeIf { it.isNotBlank() }
              ?: "Could not claim referral reward (HTTP ${res.code}).",
          )
        }
      }
    }
  }

  /**
   * Sends an authenticated owner ↔ staff push + inbox notification through the Vercel backend.
   * Server verifies business ownership or active staff membership before delivering.
   */
  suspend fun sendEventNotification(
    ownerUid: String,
    businessId: String,
    target: String = "OWNER",
    title: String,
    body: String,
    route: String = "dashboard",
    type: String = "TEAM_EVENT",
  ): Result<Boolean> = withContext(Dispatchers.IO) {
    runCatching {
      if (!isConfigured || ownerUid.isBlank() || businessId.isBlank()) return@runCatching false
      val idToken = fetchFirebaseIdToken()
      val payload = JSONObject().apply {
        put("ownerUid", ownerUid)
        put("businessId", businessId)
        put("target", target)
        put("title", title)
        put("body", body)
        put("route", route)
        put("type", type)
      }
      val req = Request.Builder()
        .url("${backendBaseUrl.trimEnd('/')}/send-event-notification")
        .header("Authorization", "Bearer $idToken")
        .header("Content-Type", "application/json")
        .post(payload.toString().toRequestBody(jsonMedia))
        .build()

      http.newCall(req).execute().use { res -> res.isSuccessful }
    }
  }

  companion object {
    internal fun parseReferralResult(json: JSONObject?, ok: Boolean): ReferralActionResult {
      val message = json?.optString("error").orEmpty()
        .ifBlank { json?.optString("message").orEmpty() }
      return ReferralActionResult(
        ok = ok,
        rewarded = json?.optBoolean("rewarded", false) ?: false,
        alreadyRewarded = json?.optBoolean("alreadyRewarded", false) ?: false,
        bonusDays = json?.optInt("bonusDays", 0) ?: 0,
        reason = json?.optString("reason").orEmpty(),
        message = message,
      )
    }
    internal fun parseVerifyResult(json: JSONObject?, fallbackOrderId: String): CashfreeVerifyResult =
      CashfreeVerifyResult(
        orderId = json?.optString("orderId").orEmpty().ifBlank { fallbackOrderId },
        orderStatus = json?.optString("orderStatus").orEmpty().ifBlank { "ACTIVE" },
        fulfilled = json?.optBoolean("fulfilled", false) ?: false,
        planTier = json?.optString("planTier").orEmpty(),
        expiresAtMs = json?.optLong("expiresAtMs", 0L) ?: 0L,
        reason = json?.optString("reason").orEmpty(),
      )

    internal fun parseTrialStartResult(json: JSONObject?, httpCode: Int): TrialStartResult {
      val isConflict = httpCode == 409
      val rawMessage = json?.optString("error").orEmpty()
        .ifBlank { json?.optString("message").orEmpty() }
      return TrialStartResult(
        started = if (isConflict) false else (json?.optBoolean("started", false) ?: false),
        alreadyUsed = json?.optBoolean("alreadyUsed", isConflict) ?: isConflict,
        trialUsed = json?.optBoolean("trialUsed", isConflict) ?: isConflict,
        trialEndsAtMs = json?.optLong("trialEndsAtMs", 0L) ?: 0L,
        message = if (isConflict && rawMessage.isBlank()) {
          "14-day free trial has already been used on this account."
        } else {
          rawMessage
        },
      )
    }
  }

  fun launchCheckout(
    activity: ComponentActivity,
    session: CashfreeOrderSession,
  ): Result<Unit> = runCatching {
    val env = if (session.environment.equals("PRODUCTION", ignoreCase = true)) {
      CFSession.Environment.PRODUCTION
    } else {
      CFSession.Environment.SANDBOX
    }
    val cfSession = CFSession.CFSessionBuilder()
      .setEnvironment(env)
      .setPaymentSessionID(session.paymentSessionId)
      .setOrderId(session.orderId)
      .build()
    val webCheckout = CFWebCheckoutPayment.CFWebCheckoutPaymentBuilder()
      .setSession(cfSession)
      .build()
    val service = CFPaymentGatewayService.getInstance()
    if (activity is CFCheckoutResponseCallback) {
      service.setCheckoutCallback(activity)
    }
    service.doPayment(activity, webCheckout)
  }.recoverCatching { err ->
    if (err is CFException) {
      throw IllegalStateException(err.message ?: "Unable to open Cashfree checkout.")
    }
    throw err
  }
}
