package com.studentbudget.tracker.data.gotyme

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.studentbudget.tracker.MainActivity
import com.studentbudget.tracker.R
import com.studentbudget.tracker.data.local.BudgetDatabase
import com.studentbudget.tracker.data.local.BudgetPreferences
import com.studentbudget.tracker.data.repository.BudgetRepository
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.domain.GoTymeParseResult
import com.studentbudget.tracker.domain.GoTymeParser
import com.studentbudget.tracker.domain.GoTymeSyncRecord
import com.studentbudget.tracker.domain.TransferDirection
import com.studentbudget.tracker.widget.BudgetWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private fun repositoryFor(context: Context) = BudgetRepository(
    BudgetDatabase.getInstance(context.applicationContext).budgetDao(),
    BudgetPreferences(context.applicationContext)
)

/**
 * Watches for GoTyme "GoalSave" notifications and adds the transfers to savings.
 * Only GoTyme notifications with a "GoalSave" title are read; everything else is skipped
 * without being looked at further, and nothing from other apps is stored.
 */
class GoTymeListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        // Catch transfers that arrived while the listener wasn't running (duplicates are ignored).
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        active.forEach { sbn -> scope.launch { handle(sbn) } }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        scope.launch { handle(sbn) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        if (!GoTymeParser.looksLikeGoalSave(title)) return

        val repository = repositoryFor(this)
        val settings = repository.goTymeSyncSettings()
        if (!settings.enabled || sbn.postTime < settings.enabledAtMs) return

        if (!sbn.packageName.contains("tyme", ignoreCase = true)) {
            repository.setGoTymeIssue("Ignored a GoalSave notification from ${sbn.packageName}")
            return
        }

        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()

        when (val result = GoTymeParser.parse(title, text)) {
            is GoTymeParseResult.Transfer -> {
                val record = repository.applyGoTymeTransfer(result.transfer) ?: return
                GoTymeNotifier.showSynced(this, record)
                BudgetWidget.refresh(applicationContext)
            }
            GoTymeParseResult.Unreadable ->
                repository.setGoTymeIssue("Couldn't read a GoTyme notification: \"${title.orEmpty()}\"")
            GoTymeParseResult.NotGoalSave -> Unit
        }
    }

    companion object {
        /** True if the user has granted this app notification access. */
        fun hasAccess(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

        /** Opens the system screen where notification access is granted. */
        fun openAccessSettings(context: Context) {
            val intent: Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(context, GoTymeListenerService::class.java).flattenToString()
                )
            } else {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }.onFailure {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}

/** Posts "Synced from GoTyme" notifications with an Undo button. */
object GoTymeNotifier {
    private const val CHANNEL_ID = "gotyme_sync"
    const val EXTRA_RECORD_ID = "gotyme_record_id"

    private fun notificationId(recordId: String) = recordId.hashCode()

    private fun canPost(context: Context): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun describe(record: GoTymeSyncRecord): String {
        val sign = if (record.direction == TransferDirection.INTO_SAVINGS) "+" else "−"
        val where = if (record.direction == TransferDirection.INTO_SAVINGS) "into savings" else "out of savings"
        val xp = when {
            record.xpDelta > 0 -> " (+${record.xpDelta} XP)"
            record.xpDelta < 0 -> " (${record.xpDelta} XP)"
            else -> ""
        }
        return "$sign${BudgetLogic.formatPeso(record.amount)} $where$xp"
    }

    fun showSynced(context: Context, record: GoTymeSyncRecord) {
        if (!canPost(context)) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.gotyme_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = context.getString(R.string.gotyme_channel_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val undoIntent = PendingIntent.getBroadcast(
            context,
            notificationId(record.id),
            Intent(context, GoTymeUndoReceiver::class.java).putExtra(EXTRA_RECORD_ID, record.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("🏦 Synced from GoTyme")
            .setContentText(describe(record))
            .setContentIntent(openApp)
            .addAction(0, "Undo", undoIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(notificationId(record.id), notification)
        }
    }

    fun cancel(context: Context, recordId: String) {
        NotificationManagerCompat.from(context).cancel(notificationId(recordId))
    }
}

/** Handles the Undo button on a "Synced from GoTyme" notification. */
class GoTymeUndoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val recordId = intent.getStringExtra(GoTymeNotifier.EXTRA_RECORD_ID) ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                repositoryFor(context).undoGoTymeTransfer(recordId)
                GoTymeNotifier.cancel(context, recordId)
                BudgetWidget.refresh(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
