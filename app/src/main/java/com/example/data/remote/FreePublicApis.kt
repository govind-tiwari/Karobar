package com.example.data.remote

import android.util.Log
import com.example.domain.IndianState
import com.example.domain.IndianStates
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class IfscLookupResult(
  val ifsc: String,
  val bankName: String,
  val branch: String,
  val address: String,
  val city: String,
  val state: String,
)

data class PincodeLookupResult(
  val pincode: String,
  val district: String,
  val stateName: String,
  val stateCode: String?,
  val postOffice: String,
)

data class GstinLookupResult(
  val gstin: String,
  val legalName: String,
  val tradeName: String,
  val status: String,
  val registrationDate: String,
  val constitution: String,
  val taxpayerType: String,
  val address: String,
  val city: String,
  val stateName: String,
  val stateCode: String,
  val pincode: String,
  val businessActivities: List<String>,
)

data class GstinHttpResponse(
  val code: Int,
  val body: String,
  val upstreamStatus: String? = null,
)

data class GstinRequestLog(
  val correlationId: String,
  val timestampMs: Long,
  val durationMs: Long,
  val httpStatus: Int?,
  val failureCategory: String,
  val sanitizedError: String,
  val upstreamStatus: String,
  val retryCount: Int,
  val outcome: String,
  val fromCache: Boolean = false,
)

object FreePublicApis {
  private const val GST_LOG_TAG = "GstLookup"
  private const val GST_CACHE_TTL_MS = 5 * 60_000L
  private const val MAX_TRANSIENT_RETRIES = 2

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .callTimeout(18, TimeUnit.SECONDS)
      .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
      .retryOnConnectionFailure(true)
      .build()

  private data class CachedGstin(val result: GstinLookupResult, val savedAtMs: Long)

  private val gstCache = ConcurrentHashMap<String, CachedGstin>()
  private val inFlightMutex = Mutex()
  private val inFlightRequests = mutableMapOf<String, CompletableDeferred<Result<GstinLookupResult>>>()
  private val recentGstLogs = mutableListOf<GstinRequestLog>()
  private val logsLock = Any()

  @Volatile
  internal var gstTransport: suspend (url: String) -> GstinHttpResponse = { url ->
    val req = Request.Builder()
      .url(url)
      .addHeader("Accept", "application/json")
      .get()
      .build()
    client.newCall(req).execute().use { resp ->
      GstinHttpResponse(
        code = resp.code,
        body = resp.body?.string().orEmpty(),
        upstreamStatus = resp.header("X-Upstream-Status") ?: resp.header("Server"),
      )
    }
  }

  @Volatile
  internal var retryDelayMs: (attempt: Int) -> Long = { attempt ->
    if (attempt == 1) 400L else 900L
  }

  fun clearGstinCache() {
    gstCache.clear()
  }

  fun getRecentGstinLogs(): List<GstinRequestLog> = synchronized(logsLock) { recentGstLogs.toList() }

  internal fun clearGstinLogsForTest() = synchronized(logsLock) { recentGstLogs.clear() }

  private fun recordGstLog(entry: GstinRequestLog) {
    synchronized(logsLock) {
      recentGstLogs.add(entry)
      if (recentGstLogs.size > 50) recentGstLogs.removeAt(0)
    }
    val msg =
      "cid=${entry.correlationId} status=${entry.httpStatus ?: "N/A"} dur=${entry.durationMs}ms " +
        "cat=${entry.failureCategory} retries=${entry.retryCount} cache=${entry.fromCache} " +
        "outcome=${entry.outcome} upstream=${entry.upstreamStatus} err=${entry.sanitizedError}"
    runCatching {
      if (entry.outcome == "SUCCESS") Log.i(GST_LOG_TAG, msg) else Log.w(GST_LOG_TAG, msg)
    }
  }

  private fun sanitizeErrorSnippet(raw: String): String =
    raw.replace(Regex("[\\r\\n\\t]+"), " ")
      .replace(Regex("(Bearer|token|key|secret)[\\s:=]+\\S+", RegexOption.IGNORE_CASE), "$1=[REDACTED]")
      .trim()
      .take(180)

  /**
   * Free, open-source, no-auth IFSC lookup via Razorpay public IFSC API.
   */
  suspend fun lookupIfsc(ifscInput: String): Result<IfscLookupResult> =
    withContext(Dispatchers.IO) {
      val code = ifscInput.trim().uppercase()
      if (!code.matches(Regex("^[A-Z]{4}0[A-Z0-9]{6}$"))) {
        return@withContext Result.failure(IllegalArgumentException("Invalid IFSC format (e.g. HDFC0000001)"))
      }
      try {
        val req = Request.Builder().url("https://ifsc.razorpay.com/$code").get().build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            return@withContext Result.failure(IllegalStateException("IFSC not found (${resp.code})"))
          }
          val body = resp.body?.string().orEmpty()
          val obj = JSONObject(body)
          Result.success(
            IfscLookupResult(
              ifsc = obj.optString("IFSC", code),
              bankName = obj.optString("BANK", ""),
              branch = obj.optString("BRANCH", ""),
              address = obj.optString("ADDRESS", ""),
              city = obj.optString("CITY", ""),
              state = obj.optString("STATE", ""),
            )
          )
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  /**
   * Free, no-auth India Post pincode lookup API.
   */
  suspend fun lookupPincode(pinInput: String): Result<PincodeLookupResult> =
    withContext(Dispatchers.IO) {
      val pin = pinInput.trim()
      if (!pin.matches(Regex("^[1-9][0-9]{5}$"))) {
        return@withContext Result.failure(IllegalArgumentException("Enter a valid 6-digit Indian pincode"))
      }
      try {
        val req = Request.Builder().url("https://api.postalpincode.in/pincode/$pin").get().build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            return@withContext Result.failure(IllegalStateException("Pincode service unavailable (${resp.code})"))
          }
          val arr = JSONArray(resp.body?.string().orEmpty())
          val first = arr.optJSONObject(0) ?: return@withContext Result.failure(IllegalStateException("Empty response"))
          if (first.optString("Status") != "Success") {
            return@withContext Result.failure(IllegalStateException("Pincode not found"))
          }
          val po = first.optJSONArray("PostOffice")?.optJSONObject(0)
            ?: return@withContext Result.failure(IllegalStateException("No post office details"))
          val stateName = po.optString("State", "")
          val matchedState: IndianState? =
            IndianStates.all.firstOrNull { it.name.equals(stateName, ignoreCase = true) }
          Result.success(
            PincodeLookupResult(
              pincode = pin,
              district = po.optString("District", ""),
              stateName = matchedState?.name ?: stateName,
              stateCode = matchedState?.code,
              postOffice = po.optString("Name", ""),
            )
          )
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  /**
   * Free, no-auth Open ExchangeRate API (INR base) returning INR-per-unit-foreign-currency map.
   */
  suspend fun fetchInrRates(): Result<Map<String, Double>> =
    withContext(Dispatchers.IO) {
      try {
        val req = Request.Builder().url("https://open.er-api.com/v6/latest/INR").get().build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            return@withContext Result.failure(IllegalStateException("FX API error (${resp.code})"))
          }
          val obj = JSONObject(resp.body?.string().orEmpty())
          if (obj.optString("result") != "success") {
            return@withContext Result.failure(IllegalStateException("FX API unsuccessful"))
          }
          val ratesObj = obj.optJSONObject("rates") ?: JSONObject()
          val out = mutableMapOf<String, Double>()
          val keys = ratesObj.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            val perInr = ratesObj.optDouble(k, 0.0)
            if (perInr > 0.0) {
              out[k] = 1.0 / perInr
            }
          }
          out["INR"] = 1.0
          Result.success(out)
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  /**
   * Free GSTIN public verification & auto-fill API (`https://api.gstverify.dubey.app`).
   * Features local Mod-36 checksum validation, single-flight deduplication, short-TTL success cache,
   * exponential-backoff retry on transient 5xx/429/network timeouts (never retrying 400/404),
   * and structured diagnostic logging.
   */
  suspend fun lookupGstin(
    gstinInput: String,
    forceRefresh: Boolean = false,
  ): Result<GstinLookupResult> =
    withContext(Dispatchers.IO) {
      val clean = gstinInput.trim().uppercase()
      val correlationId = UUID.randomUUID().toString().take(8)
      val startedAt = System.currentTimeMillis()

      val validationError = IndianStates.validateGstinForLookup(clean)
      if (validationError != null) {
        recordGstLog(
          GstinRequestLog(
            correlationId = correlationId,
            timestampMs = startedAt,
            durationMs = 0L,
            httpStatus = null,
            failureCategory = "INVALID_GSTIN_LOCAL",
            sanitizedError = validationError,
            upstreamStatus = "LOCAL",
            retryCount = 0,
            outcome = "FAILURE",
          )
        )
        return@withContext Result.failure(IllegalArgumentException(validationError))
      }

      if (!forceRefresh) {
        val cached = gstCache[clean]
        if (cached != null && (startedAt - cached.savedAtMs) in 0..GST_CACHE_TTL_MS) {
          recordGstLog(
            GstinRequestLog(
              correlationId = correlationId,
              timestampMs = startedAt,
              durationMs = System.currentTimeMillis() - startedAt,
              httpStatus = 200,
              failureCategory = "NONE",
              sanitizedError = "",
              upstreamStatus = "CACHE",
              retryCount = 0,
              outcome = "SUCCESS",
              fromCache = true,
            )
          )
          return@withContext Result.success(cached.result)
        }
      }

      // Single-flight deduplication so duplicate taps share one live network request
      var isOwner = false
      val deferred =
        inFlightMutex.withLock {
          val existing = inFlightRequests[clean]
          if (existing != null) {
            existing
          } else {
            CompletableDeferred<Result<GstinLookupResult>>().also {
              inFlightRequests[clean] = it
              isOwner = true
            }
          }
        }
      if (!isOwner) {
        return@withContext deferred.await()
      }

      val result =
        try {
          executeGstinLookupWithRetry(clean, correlationId, startedAt)
        } finally {
          inFlightMutex.withLock { inFlightRequests.remove(clean) }
        }
      deferred.complete(result)
      result
    }

  private suspend fun executeGstinLookupWithRetry(
    cleanGstin: String,
    correlationId: String,
    startedAt: Long,
  ): Result<GstinLookupResult> {
    val url = "https://api.gstverify.dubey.app/api/v1/gst/details?gstin=$cleanGstin&full=false"
    var attempt = 0
    var lastStatus: Int? = null
    var lastUpstream = ""
    var lastCategory = "UNKNOWN"
    var lastErrorMsg = "GSTIN lookup failed. You can fill details manually."

    while (attempt <= MAX_TRANSIENT_RETRIES) {
      if (attempt > 0) {
        delay(retryDelayMs(attempt))
      }
      try {
        val resp = gstTransport(url)
        lastStatus = resp.code
        lastUpstream = resp.upstreamStatus.orEmpty()
        when (resp.code) {
          in 200..299 -> {
            return try {
              val parsed = parseGstinResponse(resp.body, cleanGstin)
              gstCache[cleanGstin] = CachedGstin(parsed, System.currentTimeMillis())
              recordGstLog(
                GstinRequestLog(
                  correlationId = correlationId,
                  timestampMs = startedAt,
                  durationMs = System.currentTimeMillis() - startedAt,
                  httpStatus = resp.code,
                  failureCategory = "NONE",
                  sanitizedError = "",
                  upstreamStatus = lastUpstream,
                  retryCount = attempt,
                  outcome = "SUCCESS",
                )
              )
              Result.success(parsed)
            } catch (parseErr: Exception) {
              lastCategory = "INVALID_RESPONSE"
              lastErrorMsg = sanitizeErrorSnippet(parseErr.message ?: "Unexpected GST response format")
              break
            }
          }
          400 -> {
            lastCategory = "HTTP_400_BAD_REQUEST"
            val apiMsg = runCatching { JSONObject(resp.body).optString("message") }.getOrNull().orEmpty()
            lastErrorMsg =
              apiMsg.ifBlank { "GSTIN not recognized or rejected by server (HTTP 400). Check the number or enter details manually." }
            break // Never retry invalid 400 requests
          }
          401, 403 -> {
            lastCategory = "HTTP_${resp.code}_AUTH"
            lastErrorMsg = "GST service rejected authorization (HTTP ${resp.code}). Try again later or fill manually."
            break
          }
          404 -> {
            lastCategory = "HTTP_404_NOT_FOUND"
            lastErrorMsg = "No GST registration found for $cleanGstin."
            break
          }
          429 -> {
            lastCategory = "HTTP_429_RATE_LIMIT"
            lastErrorMsg = "GST lookup rate limit reached. Please retry in a moment."
          }
          in 500..599 -> {
            lastCategory = "HTTP_${resp.code}_SERVER_ERROR"
            lastErrorMsg = "GST verification server error (HTTP ${resp.code}). Please retry or enter details manually."
          }
          else -> {
            lastCategory = "HTTP_${resp.code}_UNEXPECTED"
            lastErrorMsg = "GST lookup failed (HTTP ${resp.code})."
            break
          }
        }
      } catch (e: SocketTimeoutException) {
        lastStatus = null
        lastCategory = "TIMEOUT"
        lastErrorMsg = "GST verification timed out. Server is slow — tap Retry or fill manually."
      } catch (e: UnknownHostException) {
        lastStatus = null
        lastCategory = "NO_NETWORK"
        lastErrorMsg = "No internet connection. Check network and tap Retry."
        break // No point retrying when DNS fails immediately
      } catch (e: IOException) {
        lastStatus = null
        lastCategory = "NETWORK_IO"
        lastErrorMsg = "Network error while contacting GST service. Tap Retry or enter details manually."
      } catch (e: Exception) {
        lastStatus = null
        lastCategory = "CLIENT_EXCEPTION"
        lastErrorMsg = sanitizeErrorSnippet(e.message ?: "GST lookup failed")
        break
      }
      attempt++
    }

    val retriesUsed = attempt.coerceAtMost(MAX_TRANSIENT_RETRIES)
    recordGstLog(
      GstinRequestLog(
        correlationId = correlationId,
        timestampMs = startedAt,
        durationMs = System.currentTimeMillis() - startedAt,
        httpStatus = lastStatus,
        failureCategory = lastCategory,
        sanitizedError = sanitizeErrorSnippet(lastErrorMsg),
        upstreamStatus = lastUpstream,
        retryCount = retriesUsed,
        outcome = "FAILURE",
      )
    )
    return Result.failure(IllegalStateException(lastErrorMsg))
  }

  fun parseGstinResponse(body: String, fallbackGstin: String = ""): GstinLookupResult {
    val root = JSONObject(body)
    if (!root.optBoolean("success", false)) {
      throw IllegalStateException(root.optString("message", "GSTIN lookup unsuccessful"))
    }
    val d = root.optJSONObject("data") ?: throw IllegalStateException("GSTIN data unavailable")
    val gstin = d.optString("gstin", fallbackGstin).trim().uppercase()
    val pradr = d.optJSONObject("pradr")
    val struct = d.optJSONObject("structured_address")
    val fullAddr = d.optString("principal_address")
      .ifBlank { pradr?.optString("adr").orEmpty() }
      .ifBlank {
        listOf(
          struct?.optString("address_line1").orEmpty(),
          struct?.optString("address_line2").orEmpty(),
          struct?.optString("city").orEmpty(),
          struct?.optString("state").orEmpty(),
          struct?.optString("pincode").orEmpty(),
        ).filter { it.isNotBlank() }.joinToString(", ")
      }
    val stateStr = struct?.optString("state").orEmpty()
    val matchedState =
      IndianStates.fromGstin(gstin)
        ?: IndianStates.all.firstOrNull { it.name.equals(stateStr, ignoreCase = true) }
    val nbaArr = d.optJSONArray("nba")
    val nbaList = buildList {
      if (nbaArr != null) {
        for (i in 0 until nbaArr.length()) {
          val v = nbaArr.optString(i).trim()
          if (v.isNotEmpty()) add(v)
        }
      }
    }
    return GstinLookupResult(
      gstin = gstin,
      legalName = d.optString("lgnm").trim(),
      tradeName = d.optString("tradeNam").trim(),
      status = d.optString("sts").trim(),
      registrationDate = d.optString("rgdt").trim(),
      constitution = d.optString("ctb").trim(),
      taxpayerType = d.optString("dty").trim(),
      address = fullAddr.trim(),
      city = struct?.optString("city").orEmpty().trim(),
      stateName = matchedState?.name ?: stateStr.ifBlank { "Maharashtra" },
      stateCode = matchedState?.code ?: gstin.take(2),
      pincode = struct?.optString("pincode").orEmpty().trim(),
      businessActivities = nbaList,
    )
  }
}
