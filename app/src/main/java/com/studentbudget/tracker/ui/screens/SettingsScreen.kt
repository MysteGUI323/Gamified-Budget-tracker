package com.studentbudget.tracker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.ThemeName
import com.studentbudget.tracker.ui.AdminLockStatus
import com.studentbudget.tracker.ui.AdminLockVariant
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.ConfirmVariant
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.theme.BudgetTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    currentTheme: ThemeName,
    adminUnlocked: Boolean,
    adminLockStatus: AdminLockStatus,
    adminShakeTrigger: Int,
    onBack: () -> Unit,
    onApplyTheme: (ThemeName) -> Unit,
    onSerializeSaveFile: () -> String,
    onImportSaveFile: (String) -> AppState,
    onUnlockAdmin: (String) -> Unit,
    onLockAdmin: () -> Unit,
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

    var selectedTheme by remember { mutableStateOf(currentTheme) }
    var themeMenuExpanded by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }

    val shakeOffset = remember { Animatable(0f) }

    var dialogOpen by remember { mutableStateOf(false) }
    var dialogTitle by remember { mutableStateOf("") }
    var dialogMessage by remember { mutableStateOf("") }
    var dialogInfoOnly by remember { mutableStateOf(true) }
    var dialogConfirmLabel by remember { mutableStateOf("Confirm") }
    var dialogVariant by remember { mutableStateOf(ConfirmVariant.DANGER) }
    var dialogAction by remember { mutableStateOf<() -> Unit>({}) }

    LaunchedEffect(currentTheme) {
        selectedTheme = currentTheme
    }

    LaunchedEffect(adminShakeTrigger) {
        if (adminShakeTrigger > 0) {
            listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 42))
            }
        }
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
            dialogTitle = if (result.isSuccess) "Backup Exported" else "Oops"
            dialogMessage = if (result.isSuccess) {
                "Saved Desktop-compatible .dat backup successfully."
            } else {
                "Could not export backup file."
            }
            dialogInfoOnly = true
            dialogConfirmLabel = "OK"
            dialogVariant = ConfirmVariant.ACCENT
            dialogAction = { dialogOpen = false }
            dialogOpen = true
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
                dialogTitle = "Backup Restored"
                dialogMessage =
                    "Imported ${restored.expenses.size} expenses and ${restored.savingsGoals.size} savings goals."
                dialogInfoOnly = true
                dialogConfirmLabel = "OK"
                dialogVariant = ConfirmVariant.ACCENT
                dialogAction = { dialogOpen = false }
                dialogOpen = true
            }.onFailure {
                dialogTitle = "Oops"
                dialogMessage = "Could not read that backup file."
                dialogInfoOnly = true
                dialogConfirmLabel = "OK"
                dialogVariant = ConfirmVariant.ACCENT
                dialogAction = { dialogOpen = false }
                dialogOpen = true
            }
        }
    }

    fun confirmAndRun(message: String, doneMessage: String, action: () -> Unit) {
        dialogTitle = "Confirm Admin Action"
        dialogMessage = message
        dialogInfoOnly = false
        dialogConfirmLabel = "Confirm"
        dialogVariant = ConfirmVariant.DANGER
        dialogAction = {
            action()
            dialogTitle = "Admin"
            dialogMessage = doneMessage
            dialogInfoOnly = true
            dialogConfirmLabel = "OK"
            dialogVariant = ConfirmVariant.ACCENT
            dialogAction = { dialogOpen = false }
            dialogOpen = true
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
        // Appearance Card
        ThemedCard(borderColor = colors.accent) {
            Text(
                text = "🎨 Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Change the app color theme. Applies instantly and saves with your data.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { themeMenuExpanded = true },
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.input,
                            contentColor = colors.textPrimary
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_theme_selector")
                    ) {
                        Text(selectedTheme.displayName, modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Choose theme"
                        )
                    }

                    DropdownMenu(
                        expanded = themeMenuExpanded,
                        onDismissRequest = { themeMenuExpanded = false },
                        modifier = Modifier.background(colors.card)
                    ) {
                        ThemeName.entries.forEach { themeOption ->
                            DropdownMenuItem(
                                text = {
                                    Text(themeOption.displayName, color = colors.textPrimary)
                                },
                                onClick = {
                                    selectedTheme = themeOption
                                    themeMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Button(
                    onClick = { onApplyTheme(selectedTheme) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_apply_theme_button")
                ) {
                    Text("Apply")
                }
            }
        }

        // Persistence & Backup Card
        ThemedCard(borderColor = colors.border) {
            Text(
                text = "💾 Persistence & Backup",
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Export a Desktop-compatible .dat save file or import an existing save file (v2.0 and v3.0 supported).",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { exportLauncher.launch("budget_tracker_save.dat") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_export_backup_button")
                ) {
                    Text("Export .dat")
                }

                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.input,
                        contentColor = colors.textPrimary
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_import_backup_button")
                ) {
                    Text("Import .dat")
                }
            }
        }

        // Admin Access Card
        ThemedCard(borderColor = colors.border) {
            Text(
                text = "[ SETTINGS ] Admin Access",
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Enter the admin password to unlock developer tools.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    enabled = !adminUnlocked,
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.input,
                        unfocusedContainerColor = colors.input,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                        .testTag("settings_admin_password_input")
                )

                Button(
                    onClick = {
                        val submitted = passwordInput
                        passwordInput = ""
                        onUnlockAdmin(submitted)
                    },
                    enabled = !adminUnlocked,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_admin_unlock_button")
                ) {
                    Text("Unlock")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = adminLockStatus.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = if (adminLockStatus.variant == AdminLockVariant.UNLOCKED) {
                    colors.success
                } else {
                    colors.danger
                },
                modifier = Modifier.testTag("settings_admin_status_text")
            )
        }

        // Admin Developer Tools (when unlocked)
        if (adminUnlocked) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "[ ADMIN ] Developer Tools",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.warning
                )
                Button(
                    onClick = onLockAdmin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_lock_admin_button")
                ) {
                    Text("Lock Admin")
                }
            }

            AdminResetCard(
                title = "Reset Savings Progress",
                description = "Clears current savings amount and resets goal back to ₱1,000.00.",
                buttonLabel = "Reset Savings",
                accentColor = colors.warning,
                testTag = "admin_reset_savings_button",
                onClick = {
                    confirmAndRun(
                        message = "Reset savings to zero and goal to ₱1,000.00?",
                        doneMessage = "Savings reset.",
                        action = onResetSavings
                    )
                }
            )

            AdminResetCard(
                title = "Reset XP & Level",
                description = "Wipes all XP and sets level back to 1 (Broke Boy). Savings amount is kept.",
                buttonLabel = "Reset XP",
                accentColor = colors.warning,
                testTag = "admin_reset_xp_button",
                onClick = {
                    confirmAndRun(
                        message = "Reset all XP and level back to 1?",
                        doneMessage = "XP reset.",
                        action = onResetXP
                    )
                }
            )

            AdminResetCard(
                title = "Reset Savings + XP",
                description = "Full savings tab wipe — clears savings, goal, XP, and level all at once.",
                buttonLabel = "Full Savings Reset",
                accentColor = colors.danger,
                testTag = "admin_reset_savings_xp_button",
                onClick = {
                    confirmAndRun(
                        message = "Full reset: savings, goal, XP, and level will all be cleared. Sure?",
                        doneMessage = "Full savings reset done.",
                        action = onResetSavingsAndXP
                    )
                }
            )

            AdminResetCard(
                title = "Reset Everything",
                description = "Nuclear option. Wipes all expenses, budget, savings, and XP.",
                buttonLabel = "FULL APP RESET",
                accentColor = colors.danger,
                testTag = "admin_full_reset_button",
                onClick = {
                    confirmAndRun(
                        message = "This will wipe ALL data — expenses, budget, savings, and XP. No undo. Really?",
                        doneMessage = "Full app reset done. Fresh slate.",
                        action = onFullReset
                    )
                }
            )

            Text(
                text = "All resets auto-save immediately.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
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

@Composable
private fun AdminResetCard(
    title: String,
    description: String,
    buttonLabel: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = BudgetTheme.colors
    ThemedCard(borderColor = accentColor) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = accentColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag)
        ) {
            Text(buttonLabel)
        }
    }
}
