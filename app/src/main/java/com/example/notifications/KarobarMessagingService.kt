package com.example.notifications

import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles Firebase Cloud Messaging (FCM) tokens and incoming server push notifications
 * (plan activation, referral rewards, expiry alerts, and owner/staff updates).
 */
class KarobarMessagingService : FirebaseMessagingService() {
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    serviceScope.launch {
      persistFcmToken(applicationContext, token)
    }
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    val title = message.notification?.title
      ?: message.data["title"]
      ?: "Karobar"
    val body = message.notification?.body
      ?: message.data["body"]
      ?: return
    val targetRoute = message.data["route"]
      ?: message.data[NotificationHelper.EXTRA_NAV_ROUTE]
      ?: "dashboard"
    val notifId = (message.messageId?.hashCode() ?: body.hashCode()).let { h ->
      if (h == Int.MIN_VALUE) 2000 else kotlin.math.abs(h % 100_000) + 2000
    }
    NotificationHelper.ensureChannel(applicationContext)
    NotificationHelper.postAlert(
      context = applicationContext,
      id = notifId,
      title = title,
      body = body,
      targetRoute = targetRoute,
    )
  }

  companion object {
    private const val TAG = "KarobarFCM"

    fun syncCurrentToken(context: android.content.Context) {
      runCatching {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
          if (!token.isNullOrBlank()) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
              persistFcmToken(context.applicationContext, token)
            }
          }
        }
      }.onFailure { err ->
        Log.w(TAG, "FCM token fetch skipped: ${err.message}")
      }
    }

    private fun tokenDocId(token: String): String {
      val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
      return digest.take(16).joinToString("") { "%02x".format(it) }
    }

    fun persistFcmToken(context: android.content.Context, token: String) {
      if (token.isBlank()) return
      val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
      runCatching {
        val dbId = context.getString(R.string.firestore_database_id)
        val firestore =
          if (dbId.isNotBlank() && dbId != "(default)") FirebaseFirestore.getInstance(dbId)
          else FirebaseFirestore.getInstance()
        val docId = tokenDocId(token)
        firestore.collection("users")
          .document(uid)
          .collection("fcmTokens")
          .document(docId)
          .set(
            mapOf(
              "token" to token,
              "platform" to "android",
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
      }.onFailure { err ->
        Log.w(TAG, "FCM token save failed: ${err.message}")
      }
    }
  }
}
