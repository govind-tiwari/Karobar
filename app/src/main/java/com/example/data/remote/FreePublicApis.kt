package com.example.data.remote

import com.example.domain.IndianState
import com.example.domain.IndianStates
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

object FreePublicApis {
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .build()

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
}
