package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.LekhaDatabase
import com.example.data.local.UserPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.domain.RecurringScheduleHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

object NotificationHelper {
  const val CHANNEL_ID = "lekhabill_alerts"
  private const val NOTIFICATION_ID_REMINDER = 1001
  private const val NOTIFICATION_ID_LOW_STOCK = 1002
  private const val NOTIFICATION_ID_EXPIRY = 1003
  private const val NOTIFICATION_ID_OVERDUE = 1004
  private const val NOTIFICATION_ID_RECURRING = 1005
  private const val NOTIFICATION_ID_DAILY_SUMMARY = 1006
  private const val NOTIFICATION_ID_STAFF_REMINDER = 1007

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
      val existing = mgr.getNotificationChannel(CHANNEL_ID)
      if (existing == null) {
        val channel =
          NotificationChannel(
            CHANNEL_ID,
            "Reminders, Stock & Billing Alerts",
            NotificationManager.IMPORTANCE_DEFAULT,
          ).apply {
            description = "Payment follow-ups, overdue invoices, low/expiring stock, and recurring invoices"
          }
        mgr.createNotificationChannel(channel)
      }
    }
  }

  @SuppressLint("MissingPermission")
  private fun postAlert(context: Context, id: Int, title: String, text: String) {
    if (!hasNotificationPermission(context)) return
    ensureChannel(context)
    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pending =
      PendingIntent.getActivity(
        context,
        id,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setContentIntent(pending)
        .setAutoCancel(true)
        .build()
    NotificationManagerCompat.from(context).notify(id, notification)
  }

  fun showReminderAlert(context: Context, dueCount: Int, titlePreview: String) {
    if (dueCount <= 0) return
    val text =
      if (dueCount == 1) titlePreview
      else "$dueCount follow-up reminders due (incl. $titlePreview)"
    postAlert(context, NOTIFICATION_ID_REMINDER, "Karobar Follow-up Due", text)
  }

  fun showLowStockAlert(context: Context, lowStockCount: Int, itemNamesPreview: String) {
    if (lowStockCount <= 0) return
    postAlert(context, NOTIFICATION_ID_LOW_STOCK, "Low Stock Alert", "$lowStockCount items low on stock: $itemNamesPreview")
  }

  fun showExpiryAlert(context: Context, count: Int, itemNamesPreview: String) {
    if (count <= 0) return
    postAlert(context, NOTIFICATION_ID_EXPIRY, "Batch Expiry Alert", "$count items expiring soon or expired: $itemNamesPreview")
  }

  fun showOverdueAlert(context: Context, count: Int, partyPreview: String) {
    if (count <= 0) return
    postAlert(context, NOTIFICATION_ID_OVERDUE, "Overdue Invoices Alert", "$count overdue bills (incl. $partyPreview)")
  }

  fun showRecurringIssuedAlert(context: Context, count: Int) {
    if (count <= 0) return
    postAlert(context, NOTIFICATION_ID_RECURRING, "Recurring Invoices Issued", "$count scheduled recurring invoice(s) generated automatically.")
  }

  fun showDailySummaryAlert(context: Context, overdueCount: Int, dueFollowups: Int) {
    postAlert(
      context,
      NOTIFICATION_ID_DAILY_SUMMARY,
      "Karobar Daily Digest",
      "Pending checks: $overdueCount overdue bills, $dueFollowups follow-up reminders.",
    )
  }

  fun showStaffAttendanceAlert(context: Context) {
    postAlert(
      context,
      NOTIFICATION_ID_STAFF_REMINDER,
      "Staff Attendance Reminder",
      "Don't forget to mark today's staff attendance & overtime in Karobar.",
    )
  }
}

class ReminderAndStockWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    return try {
      val dao = LekhaDatabase.getInstance(applicationContext).lekhaDao()
      val now = System.currentTimeMillis()
      val dueReminders = dao.getDueReminders(now)
      if (dueReminders.isNotEmpty()) {
        val first = dueReminders.first()
        NotificationHelper.showReminderAlert(
          context = applicationContext,
          dueCount = dueReminders.size,
          titlePreview = "${first.partyName}: ${first.title}",
        )
      }
      val lowStock = dao.getLowStockItems()
      if (lowStock.isNotEmpty()) {
        val preview = lowStock.take(3).joinToString(", ") { it.name }
        NotificationHelper.showLowStockAlert(
          context = applicationContext,
          lowStockCount = lowStock.size,
          itemNamesPreview = preview,
        )
      }
      val expiring = dao.getExpiringItems(now + 30L * 86_400_000L)
      if (expiring.isNotEmpty()) {
        NotificationHelper.showExpiryAlert(
          context = applicationContext,
          count = expiring.size,
          itemNamesPreview = expiring.take(3).joinToString(", ") { it.name },
        )
      }
      val prefs = UserPreferences(applicationContext)
      val overdueEnabled = prefs.overdueAlertsEnabled.first()
      val dailySummaryOn = prefs.dailySummaryEnabled.first()
      val staffReminderOn = prefs.staffReminderEnabled.first()

      val overdue = dao.getOverdueInvoices(now)
      if (overdueEnabled && overdue.isNotEmpty()) {
        NotificationHelper.showOverdueAlert(
          context = applicationContext,
          count = overdue.size,
          partyPreview = overdue.first().partyName,
        )
      }
      if (dailySummaryOn && (overdue.isNotEmpty() || dueReminders.isNotEmpty())) {
        NotificationHelper.showDailySummaryAlert(applicationContext, overdue.size, dueReminders.size)
      }
      if (staffReminderOn) {
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hr >= 9) {
          NotificationHelper.showStaffAttendanceAlert(applicationContext)
        }
      }
      val issued = RecurringScheduleHelper.processDueTemplates(dao, now)
      if (issued > 0) {
        NotificationHelper.showRecurringIssuedAlert(applicationContext, issued)
      }
      Result.success()
    } catch (_: Exception) {
      Result.retry()
    }
  }
}

class CloudSyncWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
    return try {
      val prefs = UserPreferences(applicationContext)
      val dao = LekhaDatabase.getInstance(applicationContext).lekhaDao()
      val dbId = applicationContext.getString(R.string.firestore_database_id)
      val firestore =
        if (dbId.isNotBlank() && dbId != "(default)") FirebaseFirestore.getInstance(dbId)
        else FirebaseFirestore.getInstance()
      val repo = FirestoreSyncRepository(firestore, dao)
      repo.fetchEntitlement(uid).getOrNull()?.let { remote ->
        prefs.applyRemoteEntitlement(remote)
      }
      val ent = prefs.entitlementState.first()
      if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.AUTO_CLOUD_SYNC, ent)) {
        return Result.success()
      }
      val res = repo.syncBidirectional(uid)
      if (res.isSuccess) {
        prefs.setLastSyncMs(uid, res.getOrThrow().syncedAtMs)
        Result.success()
      } else {
        Result.retry()
      }
    } catch (_: Exception) {
      Result.retry()
    }
  }
}

object NotificationScheduler {
  private const val PERIODIC_WORK_NAME = "lekhabill_reminders_and_stock_periodic"
  private const val CLOUD_SYNC_WORK_NAME = "lekhabill_background_cloud_sync"

  fun schedulePeriodic(context: Context) {
    NotificationHelper.ensureChannel(context)
    val wm = WorkManager.getInstance(context.applicationContext)
    val req = PeriodicWorkRequestBuilder<ReminderAndStockWorker>(6, TimeUnit.HOURS).build()
    wm.enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)

    val syncConstraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    val syncReq =
      PeriodicWorkRequestBuilder<CloudSyncWorker>(6, TimeUnit.HOURS)
        .setConstraints(syncConstraints)
        .build()
    wm.enqueueUniquePeriodicWork(CLOUD_SYNC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, syncReq)
  }

  fun triggerImmediateCheck(context: Context) {
    NotificationHelper.ensureChannel(context)
    val req = OneTimeWorkRequestBuilder<ReminderAndStockWorker>().build()
    WorkManager.getInstance(context.applicationContext).enqueue(req)
  }
}
