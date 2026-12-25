package com.example.billing

import com.example.BuildConfig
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

/**
 * Authenticated calls to the Karobar backend that are NOT payments.
 * The Play build ships without any payment SDK or checkout; this client only
 * sends team event notifications and requests server-side account deletion.
 */
class BackendClient(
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
      ?: throw IllegalStateException("Please sign in with Google first.")
    val result = user.getIdToken(forceRefresh).await()
    return result.token?.takeIf { it.isNotBlank() }
      ?: throw IllegalStateException("Could not verify your login session. Please try again.")
  }

  private suspend fun executeAuthedPost(path: String, jsonBody: String): Pair<Int, String> {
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

  /**
   * Sends an authenticated owner ↔ staff push + inbox notification through the backend.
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
      val payload = JSONObject().apply {
        put("ownerUid", ownerUid)
        put("businessId", businessId)
        put("target", target)
        put("title", title)
        put("body", body)
        put("route", route)
        put("type", type)
      }
      val (code, _) = executeAuthedPost("/send-event-notification", payload.toString())
      code in 200..299
    }
  }

  /**
   * Asks the backend to delete server-only records the client cannot delete
   * (entitlement, payment orders, plan badges, and any remaining user data).
   * Must be called while still signed in; the server identifies the account
   * from the Firebase ID token, never from a client-supplied uid.
   */
  suspend fun deleteAccountOnServer(): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      check(isConfigured) { "Account deletion server is not configured yet." }
      val (code, raw) = executeAuthedPost("/delete-account", "{}")
      if (code !in 200..299) {
        val json = runCatching { JSONObject(raw) }.getOrNull()
        throw IllegalStateException(
          json?.optString("error")?.takeIf { it.isNotBlank() }
            ?: "Server could not delete account data (HTTP $code).",
        )
      }
    }
  }
}
