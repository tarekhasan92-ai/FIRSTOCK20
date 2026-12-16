package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.FirozaApplication
import com.example.MainActivity
import com.example.R
import com.example.i18n.AppLang
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object AlertNotifier {
    const val CHANNEL_ID = "firoza_business_alerts"
    private const val JOB_ID = 4201
    private const val NOTIF_LOW_STOCK = 9101
    private const val NOTIF_OVERDUE = 9102

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Business Stock & Due Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts for low warehouse stock and overdue retailer balances"
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun schedulePeriodicChecks(context: Context, enabled: Boolean = true) {
        runCatching {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (!enabled) {
                scheduler.cancel(JOB_ID)
                return
            }
            val component = ComponentName(context, AlertSyncJobService::class.java)
            val intervalMs = 12L * 60L * 60L * 1000L // every 12 hours
            val job = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(intervalMs)
                .setPersisted(false)
                .build()
            scheduler.schedule(job)
        }
    }

    suspend fun evaluateAndNotify(context: Context, forceCheck: Boolean = false): Pair<Int, Int> {
        val app = context.applicationContext as? FirozaApplication ?: return 0 to 0
        val enabled = app.preferences.alertsEnabledFlow.first()
        if (!enabled && !forceCheck) return 0 to 0

        val snapshot = app.repository.loadWidgetSnapshot()
        if (!snapshot.signedIn) return 0 to 0

        val lowStockCount = if (snapshot.isAdmin) snapshot.lowStockCount else 0
        val overdueCount = snapshot.overdueCount

        if ((lowStockCount > 0 || overdueCount > 0) && hasNotificationPermission(context)) {
            ensureChannel(context)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val mgr = NotificationManagerCompat.from(context)
            val isBn = snapshot.lang == AppLang.BN

            if (lowStockCount > 0) {
                val title = if (isBn) "কম স্টক সতর্কতা ($lowStockCount টি)" else "Low Stock Alert ($lowStockCount)"
                val body = snapshot.lowStockItems.take(3).joinToString(", ") { "${it.name} (${it.qty})" }
                val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_widget_inventory)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build()
                runCatching {
                    mgr.notify(NOTIF_LOW_STOCK, notif)
                }
            }
            if (overdueCount > 0) {
                val overdueDays = app.preferences.overdueDaysFlow.first()
                val title = if (isBn) {
                    "$overdueCount টি দোকানে ${overdueDays}+ দিনের বাকি"
                } else {
                    "$overdueCount Overdue Retailers (${overdueDays}d+)"
                }
                val body = if (isBn) {
                    "মোট ওভারডিউ: ${Formatters.money(snapshot.overdueTotal)}"
                } else {
                    "Overdue total: ${Formatters.money(snapshot.overdueTotal)}"
                }
                val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_widget_inventory)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build()
                runCatching {
                    mgr.notify(NOTIF_OVERDUE, notif)
                }
            }
        }
        return lowStockCount to overdueCount
    }
}

class AlertSyncJobService : JobService() {
    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )

    override fun onStartJob(params: JobParameters?): Boolean {
        serviceScope.launch {
            try {
                runCatching { AlertNotifier.evaluateAndNotify(applicationContext, forceCheck = false) }
            } finally {
                runCatching { jobFinished(params, false) }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        serviceScope.cancel()
        return false
    }
}
