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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object NotificationHelper {
  const val CHANNEL_ID = "lekhabill_alerts"
  const val EXTRA_NAV_ROUTE = "karobar_nav_route"
  private const val ROUTE_DASHBOARD = "dashboard"
  private const val ROUTE_INVOICES = "invoices"
  private const val ROUTE_ITEMS = "items"
  private const val ROUTE_STAFF_ATTENDANCE = "staff_attendance"
  private const val ROUTE_PRICING = "pricing"
  private const val NOTIFICATION_ID_REMINDER = 1001
  private const val NOTIFICATION_ID_LOW_STOCK = 1002
  private const val NOTIFICATION_ID_EXPIRY = 1003
  private const val NOTIFICATION_ID_OVERDUE = 1004
  private const val NOTIFICATION_ID_RECURRING = 1005
  private const val NOTIFICATION_ID_DAILY_SUMMARY = 1006
  private const val NOTIFICATION_ID_STAFF_REMINDER = 1007
  private const val NOTIFICATION_ID_SUB_EXPIRY = 1008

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
  internal fun postAlert(
    context: Context,
    id: Int,
    title: String,
    text: String,
    targetRoute: String? = null,
  ) {
    if (!hasNotificationPermission(context)) return
    if (title.isBlank() && text.isBlank()) return
    ensureChannel(context)
    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (!targetRoute.isNullOrBlank()) {
          putExtra(EXTRA_NAV_ROUTE, targetRoute)
        }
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
    postAlert(context, NOTIFICATION_ID_REMINDER, "Karobar Follow-up Due", text, ROUTE_INVOICES)
  }

  fun showLowStockAlert(context: Context, lowStockCount: Int, itemNamesPreview: String) {
    if (lowStockCount <= 0) return
    postAlert(
      context,
      NOTIFICATION_ID_LOW_STOCK,
      "Low Stock Alert",
      "$lowStockCount items low on stock: $itemNamesPreview",
      ROUTE_ITEMS,
    )
  }

  fun showExpiryAlert(context: Context, count: Int, itemNamesPreview: String) {
    if (count <= 0) return
    postAlert(
      context,
      NOTIFICATION_ID_EXPIRY,
      "Batch Expiry Alert",
      "$count items expiring soon or expired: $itemNamesPreview",
      ROUTE_ITEMS,
    )
  }

  fun showOverdueAlert(context: Context, count: Int, partyPreview: String) {
    if (count <= 0) return
    postAlert(
      context,
      NOTIFICATION_ID_OVERDUE,
      "Overdue Invoices Alert",
      "$count overdue bills (incl. $partyPreview)",
      ROUTE_INVOICES,
    )
  }

  fun showRecurringIssuedAlert(context: Context, count: Int) {
    if (count <= 0) return
    postAlert(
      context,
      NOTIFICATION_ID_RECURRING,
      "Recurring Invoices Issued",
      "$count scheduled recurring invoice(s) generated automatically.",
      ROUTE_INVOICES,
    )
  }

  fun showDailySummaryAlert(
    context: Context,
    overdueCount: Int,
    dueFollowups: Int,
    lowStockCount: Int = 0,
  ) {
    val parts = buildList {
      if (overdueCount > 0) add("$overdueCount overdue bill${if (overdueCount == 1) "" else "s"}")
      if (dueFollowups > 0) add("$dueFollowups follow-up reminder${if (dueFollowups == 1) "" else "s"}")
      if (lowStockCount > 0) add("$lowStockCount low stock item${if (lowStockCount == 1) "" else "s"}")
    }
    val text =
      if (parts.isEmpty()) "All clear: no overdue bills, due follow-ups, or low stock items."
      else "Pending checks: ${parts.joinToString(", ")}."
    postAlert(
      context,
      NOTIFICATION_ID_DAILY_SUMMARY,
      "Karobar Daily Digest",
      text,
      ROUTE_DASHBOARD,
    )
  }

  fun showStaffAttendanceAlert(context: Context) {
    postAlert(
      context,
      NOTIFICATION_ID_STAFF_REMINDER,
      "Staff Attendance Reminder",
      "Don't forget to mark today's staff attendance & overtime in Karobar.",
      ROUTE_STAFF_ATTENDANCE,
    )
  }

  fun showSubscriptionExpiryAlert(context: Context, title: String, body: String) {
    postAlert(
      context,
      NOTIFICATION_ID_SUB_EXPIRY,
      title,
      body,
      ROUTE_PRICING,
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
      val prefs = UserPreferences(applicationContext)
      val now = System.currentTimeMillis()
      val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
      val canNotify = NotificationHelper.hasNotificationPermission(applicationContext)

      val dueReminders = dao.getDueReminders(now)
      if (dueReminders.isNotEmpty()) {
        val first = dueReminders.first()
        val party = first.partyName.ifBlank { "Customer" }
        val title = first.title.ifBlank { "Payment follow-up" }
        NotificationHelper.showReminderAlert(
          context = applicationContext,
          dueCount = dueReminders.size,
          titlePreview = "$party: $title",
        )
      }
      val lowStock = dao.getLowStockItems()
      if (lowStock.isNotEmpty()) {
        val preview =
          lowStock
            .mapNotNull { it.name.takeIf(String::isNotBlank) }
            .take(3)
            .joinToString(", ")
            .ifBlank { "check inventory" }
        NotificationHelper.showLowStockAlert(
          context = applicationContext,
          lowStockCount = lowStock.size,
          itemNamesPreview = preview,
        )
      }
      val expiring = dao.getExpiringItems(now + 30L * 86_400_000L)
      if (expiring.isNotEmpty()) {
        val preview =
          expiring
            .mapNotNull { it.name.takeIf(String::isNotBlank) }
            .take(3)
            .joinToString(", ")
            .ifBlank { "check batches" }
        NotificationHelper.showExpiryAlert(
          context = applicationContext,
          count = expiring.size,
          itemNamesPreview = preview,
        )
      }

      val overdueEnabled = prefs.overdueAlertsEnabled.first()
      val dailySummaryOn = prefs.dailySummaryEnabled.first()
      val staffReminderOn = prefs.staffReminderEnabled.first()

      val overdue = dao.getOverdueInvoices(now)
      if (overdueEnabled && overdue.isNotEmpty()) {
        val partyPreview = overdue.firstOrNull { it.partyName.isNotBlank() }?.partyName ?: "customer"
        NotificationHelper.showOverdueAlert(
          context = applicationContext,
          count = overdue.size,
          partyPreview = partyPreview,
        )
      }
      if (
        dailySummaryOn &&
          prefs.getLastDailySummaryDay() != today &&
          (overdue.isNotEmpty() || dueReminders.isNotEmpty() || lowStock.isNotEmpty())
      ) {
        NotificationHelper.showDailySummaryAlert(
          context = applicationContext,
          overdueCount = overdue.size,
          dueFollowups = dueReminders.size,
          lowStockCount = lowStock.size,
        )
        if (canNotify) {
          prefs.setLastDailySummaryDay(today)
        }
      }
      if (staffReminderOn && prefs.getLastStaffReminderDay() != today) {
        val hr = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        if (hr >= 9) {
          NotificationHelper.showStaffAttendanceAlert(applicationContext)
          if (canNotify) {
            prefs.setLastStaffReminderDay(today)
          }
        }
      }
      val ent = prefs.entitlementState.first()
      if (com.example.domain.KarobarBillingConfig.PAID_PLANS_ENABLED && ent.billingEnforcementEnabled && prefs.getLastSubExpiryAlertDay() != today) {
        val trialDays = ent.trialDaysRemaining(now)
        val paidDays = ent.daysUntilExpiry(now)
        val subAlert: Pair<String, String>? =
          when {
            ent.isPaidPlanActive(now) && paidDays != null && paidDays in 1..3 -> {
              val dLabel = if (paidDays == 1) "1 day" else "$paidDays days"
              "Plan Expiring in $dLabel" to
                "Your ${ent.planTier.displayName} plan expires in $dLabel. Renew now to keep all pro features active."
            }
            ent.isTrialActive(now) && trialDays in 1..3 -> {
              val dLabel = if (trialDays == 1) "1 day" else "$trialDays days"
              "Free Trial Ending in $dLabel" to
                "Your Karobar Plus trial ends in $dLabel. Upgrade to keep cloud sync, pro themes & reports."
            }
            !ent.isPaidPlanActive(now) && !ent.isTrialActive(now) && paidDays == 0 -> {
              "${ent.planTier.displayName} Plan Expired" to
                "Your ${ent.planTier.displayName} plan has expired. Renew in Plans & Pricing to restore pro features."
            }
            else -> null
          }
        if (subAlert != null) {
          NotificationHelper.showSubscriptionExpiryAlert(
            context = applicationContext,
            title = subAlert.first,
            body = subAlert.second,
          )
          if (canNotify) {
            prefs.setLastSubExpiryAlertDay(today)
          }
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
