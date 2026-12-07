package com.studentbudget.tracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.studentbudget.tracker.BuildConfig
import com.studentbudget.tracker.data.gotyme.GoTymeListenerService
import com.studentbudget.tracker.data.gotyme.GoTymeNotifier
import com.studentbudget.tracker.data.reminder.DailyReminder
import com.studentbudget.tracker.domain.GoTymeSyncRecord
import com.studentbudget.tracker.domain.TransferDirection
import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.ThemeName
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.ConfirmVariant
import com.studentbudget.tracker.ui.components.SectionHeader
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.components.filledButtonColors
import com.studentbudget.tracker.ui.components.onColorFor
import com.studentbudget.tracker.ui.theme.BudgetPalettes
import com.studentbudget.tracker.ui.theme.BudgetTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentTheme: ThemeName,
    reminderEnabled: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    onSetReminder: (Boolean, Int, Int) -> Unit,
    goTymeSyncEnabled: Boolean,
    goTymeLog: List<GoTymeSyncRecord>,
    goTymeIssue: String,
    onSetGoTymeSync: (Boolean) -> Unit,
    onUndoGoTyme: (String) -> Unit,
    onDismissGoTymeIssue: () -> Unit,
    onBack: () -> Unit,
    onApplyTheme: (ThemeName) -> Unit,
    onSerializeSaveFile: () -> String,
    onImportSaveFile: (String) -> AppState,
    onResetSavings: () -> Unit,
    onResetXP: () -> Unit,
    onResetSavingsAndXP: () -> Unit,
    onFullReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val colors = BudgetTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var dialogOpen by remember { mutableStateOf(false) }
    var dialogTitle by remember { mutableStateOf("") }
    var dialogMessage by remember { mutableStateOf("") }
    var dialogInfoOnly by remember { mutableStateOf(true) }
    var dialogConfirmLabel by remember { mutableStateOf("Confirm") }
    var dialogVariant by remember { mutableStateOf(ConfirmVariant.DANGER) }
    var dialogAction by remember { mutableStateOf<() -> Unit>({}) }

    fun showInfo(title: String, message: String) {
        dialogTitle = title
        dialogMessage = message
        dialogInfoOnly = true
        dialogConfirmLabel = "OK"
        dialogVariant = ConfirmVariant.ACCENT
        dialogAction = { dialogOpen = false }
        dialogOpen = true
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val content = onSerializeSaveFile()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output stream.")
                }
            }
            if (result.isSuccess) {
                showInfo("Backup exported", "Saved a desktop-compatible .dat backup.")
            } else {
                showInfo("Oops", "Could not export the backup file.")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Unable to open selected file.")
                }
            }
            result.onSuccess { text ->
                val restored = onImportSaveFile(text)
                showInfo(
                    "Backup restored",
                    "Imported ${restored.expenses.size} expenses and ${restored.savingsGoals.size} savings goals."
                )
            }.onFailure {
                showInfo("Oops", "Could not read that backup file.")
            }
        }
    }

    var timeDialogOpen by remember { mutableStateOf(false) }

    // Re-check notification access whenever the user comes back from system settings.
    var accessCheck by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { accessCheck++ }
    val hasListenerAccess = remember(accessCheck) { GoTymeListenerService.hasAccess(context) }

    // Lets the "Synced from GoTyme · Undo" notification show; sync works without it.
    val syncNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    fun enableGoTymeSync() {
        onSetGoTymeSync(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            syncNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (!GoTymeListenerService.hasAccess(context)) {
            GoTymeListenerService.openAccessSettings(context)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSetReminder(true, reminderHour, reminderMinute)
        } else {
            showInfo(
                "Notifications are off",
                "Allow notifications for Student Budget Tracker in your phone's settings to get reminders."
            )
        }
    }

    fun enableReminder() {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onSetReminder(true, reminderHour, reminderMinute)
            if (!DailyReminder.canPostNotifications(context)) {
                showInfo(
                    "Notifications are off",
                    "The reminder is on, but notifications are blocked for this app. Turn them on in your phone's settings."
                )
            }
        }
    }

    fun confirmAndRun(message: String, doneMessage: String, action: () -> Unit) {
        dialogTitle = "Are you sure?"
        dialogMessage = message
        dialogInfoOnly = false
        dialogConfirmLabel = "Reset"
        dialogVariant = ConfirmVariant.DANGER
        dialogAction = {
            action()
            showInfo("Done", doneMessage)
        }
        dialogOpen = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(title = "Appearance")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemeName.entries.forEach { theme ->
                ThemeOption(
                    theme = theme,
                    selected = theme == currentTheme,
                    onClick = { onApplyTheme(theme) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SectionHeader(title = "Reminders")
        ThemedCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daily reminder",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "A nudge on days you haven't logged anything yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { on ->
                        if (on) enableReminder() else onSetReminder(false, reminderHour, reminderMinute)
                    },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = colors.accent,
                        checkedThumbColor = onColorFor(colors.accent),
                        uncheckedTrackColor = colors.cardAlt,
                        uncheckedBorderColor = colors.border
                    ),
                    modifier = Modifier.testTag("settings_reminder_switch")
                )
            }
            if (reminderEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardAlt)
                        .clickable { timeDialogOpen = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("settings_reminder_time"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⏰  Remind me at ${formatTime(reminderHour, reminderMinute)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accent
                    )
                }
            }
        }

        SectionHeader(title = "GoTyme sync")
        ThemedCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🏦 Sync GoalSave transfers",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Money you move in or out of GoalSave is added to your savings automatically, with XP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = goTymeSyncEnabled,
                    onCheckedChange = { on -> if (on) enableGoTymeSync() else onSetGoTymeSync(false) },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = colors.accent,
                        checkedThumbColor = onColorFor(colors.accent),
                        uncheckedTrackColor = colors.cardAlt,
                        uncheckedBorderColor = colors.border
                    ),
                    modifier = Modifier.testTag("settings_gotyme_switch")
                )
            }

            if (goTymeSyncEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                if (hasListenerAccess) {
                    Text(
                        text = "✓ Listening for GoTyme notifications",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.success
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.warning.copy(alpha = 0.15f))
                            .clickable { GoTymeListenerService.openAccessSettings(context) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("settings_gotyme_grant_access"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚠ Notification access is off, so nothing can sync yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text("Turn on", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                    }
                }
            }

            if (goTymeIssue.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.danger.copy(alpha = 0.12f))
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = goTymeIssue,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissGoTymeIssue) {
                        Text("OK", color = colors.accent)
                    }
                }
            }

            val recent = goTymeLog.takeLast(5).reversed()
            if (recent.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Recent",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                recent.forEach { record ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = GoTymeNotifier.describe(record),
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    record.undone -> colors.textSecondary
                                    record.direction == TransferDirection.INTO_SAVINGS -> colors.success
                                    else -> colors.danger
                                }
                            )
                            Text(
                                text = record.timestampText,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        if (record.undone) {
                            Text(
                                text = "Undone",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        } else {
                            TextButton(
                                onClick = { onUndoGoTyme(record.id) },
                                modifier = Modifier.testTag("gotyme_undo_${record.id.hashCode()}")
                            ) {
                                Text("Undo", color = colors.accent)
                            }
                        }
                    }
                }
            }
        }

        SectionHeader(title = "Backup")
        ThemedCard {
            Text(
                text = "Export or import a desktop-compatible .dat save file (v2 and v3 supported).",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { exportLauncher.launch("budget_tracker_save.dat") },
                    colors = filledButtonColors(colors.accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_export_backup_button")
                ) {
                    Text("Export")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_import_backup_button")
                ) {
                    Text("Import")
                }
            }
        }

        if (BuildConfig.DEBUG) {
            SectionHeader(title = "Developer tools (debug builds only)")
            ThemedCard(borderColor = colors.danger.copy(alpha = 0.4f)) {
                ResetRow(
                    title = "Reset savings",
                    description = "Clears saved amount and sets the goal back to ₱1,000.",
                    testTag = "admin_reset_savings_button",
                    onClick = {
                        confirmAndRun("Reset savings to zero and goal to ₱1,000.00?", "Savings reset.", onResetSavings)
                    }
                )
                ResetRow(
                    title = "Reset XP & level",
                    description = "Back to level 1. Savings are kept.",
                    testTag = "admin_reset_xp_button",
                    onClick = {
                        confirmAndRun("Reset all XP and level back to 1?", "XP reset.", onResetXP)
                    }
                )
                ResetRow(
                    title = "Reset savings + XP",
                    description = "Clears savings, goal, XP and level.",
                    testTag = "admin_reset_savings_xp_button",
                    onClick = {
                        confirmAndRun(
                            "Savings, goal, XP and level will all be cleared.",
                            "Savings and XP reset.",
                            onResetSavingsAndXP
                        )
                    }
                )
                ResetRow(
                    title = "Reset everything",
                    description = "Wipes all expenses, budget, savings and XP.",
                    testTag = "admin_full_reset_button",
                    onClick = {
                        confirmAndRun(
                            "This wipes ALL data and can't be undone.",
                            "Full reset done. Fresh start.",
                            onFullReset
                        )
                    }
                )
            }
        }

        Text(
            text = "Student Budget Tracker v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        )
    }

    if (timeDialogOpen) {
        val timeState = rememberTimePickerState(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { timeDialogOpen = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Reminder time", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetReminder(true, timeState.hour, timeState.minute)
                        timeDialogOpen = false
                    },
                    modifier = Modifier.testTag("reminder_time_save_button")
                ) {
                    Text("Save", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { timeDialogOpen = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    BudgetConfirmDialog(
        open = dialogOpen,
        title = dialogTitle,
        message = dialogMessage,
        confirmLabel = dialogConfirmLabel,
        confirmVariant = dialogVariant,
        infoOnly = dialogInfoOnly,
        onConfirm = dialogAction,
        onDismiss = { dialogOpen = false }
    )
}

private fun formatTime(hour: Int, minute: Int): String =
    LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))

@Composable
private fun ThemeOption(
    theme: ThemeName,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    val preview = BudgetPalettes.forTheme(theme)
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = shape
            )
            .background(colors.card)
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("theme_option_${theme.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(preview.bg)
                .border(1.dp, preview.border, RoundedCornerShape(12.dp))
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(preview.card)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(preview.accent)
                    )
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(preview.xp)
                    )
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(preview.success)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = theme.displayName,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.accent else colors.textPrimary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ResetRow(
    title: String,
    description: String,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = BudgetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        OutlinedButton(
            onClick = onClick,
            border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = colors.danger,
                containerColor = Color.Transparent
            ),
            modifier = Modifier
                .heightIn(min = 40.dp)
                .testTag(testTag)
        ) {
            Text("Reset")
        }
    }
}
