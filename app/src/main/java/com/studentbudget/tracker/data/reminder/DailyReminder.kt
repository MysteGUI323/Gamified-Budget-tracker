package com.studentbudget.tracker.data.reminder

import android.Manifest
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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.studentbudget.tracker.MainActivity
import com.studentbudget.tracker.R
import com.studentbudget.tracker.data.local.BudgetDatabase
import com.studentbudget.tracker.data.local.BudgetPreferences
import com.studentbudget.tracker.data.repository.BudgetRepository
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.domain.Gamification
import com.studentbudget.tracker.domain.ReminderLogic
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Schedules and cancels the once-a-day "log your spending" reminder. */
object DailyReminder {
    private const val WORK_NAME = "daily_spending_reminder"
    const val CHANNEL_ID = "daily_reminder"
    private const val NOTIFICATION_ID = 1001

    fun schedule(context: Context, hour: Int, minute: Int) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(ReminderLogic.millisUntilNext(hour, minute), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    fun canPostNotifications(context: Context): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun show(context: Context, streak: Int) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (streak > 0) {
            "Log today's spending to keep your 🔥 $streak-day streak."
        } else {
            "Take 10 seconds to log what you spent today."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Did you spend anything today?")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text Spent nothing? Mark it as a no-spend day."))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }
}

/** Runs once a day; only notifies if nothing has been logged today. */
class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repository = BudgetRepository(
            BudgetDatabase.getInstance(applicationContext).budgetDao(),
            BudgetPreferences(applicationContext)
        )
        val state = repository.appStateFlow.first()
        if (!state.reminderEnabled) return Result.success()
        if (repository.isDayLogged(BudgetLogic.todayISO(), state.noSpendDays)) return Result.success()
        DailyReminder.show(
            applicationContext,
            Gamification.loggingStreak(state.expenses, noSpendDays = state.noSpendDays)
        )
        return Result.success()
    }
}
