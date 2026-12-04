package com.studentbudget.tracker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.model.SavingsGoal
import com.studentbudget.tracker.ui.SavingsToast
import com.studentbudget.tracker.ui.SavingsToastVariant
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.BudgetProgressBar
import com.studentbudget.tracker.ui.components.BudgetStatCard
import com.studentbudget.tracker.ui.components.ConfirmVariant
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

@Composable
fun SavingsScreen(
    savingsGoal: Double,
    currentSavings: Double,
    savingsGoals: List<SavingsGoal>,
    totalXP: Int,
    level: Int,
    savingsToast: SavingsToast?,
    levelFlash: Boolean,
    isWideScreen: Boolean,
    onSetSavingsGoal: (Double) -> Unit,
    onDepositSavings: (Double) -> Unit,
    onWithdrawSavings: (Double) -> Unit,
    onAddSavingsGoal: (String, Double) -> Unit,
    onRemoveSavingsGoal: (String) -> Unit,
    onClaimSavingsGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    var goalInput by remember { mutableStateOf(String.format(Locale.US, "%.2f", savingsGoal)) }
    var depositInput by remember { mutableStateOf("") }
    var withdrawInput by remember { mutableStateOf("") }
    var goalNameInput by remember { mutableStateOf("") }
    var goalTargetInput by remember { mutableStateOf("") }

    var dialogOpen by remember { mutableStateOf(false) }
    var dialogTitle by remember { mutableStateOf("") }
    var dialogMessage by remember { mutableStateOf("") }
    var dialogInfoOnly by remember { mutableStateOf(true) }
    var dialogConfirmLabel by remember { mutableStateOf("OK") }
    var dialogVariant by remember { mutableStateOf(ConfirmVariant.ACCENT) }
    var dialogAction by remember { mutableStateOf<() -> Unit>({}) }

    LaunchedEffect(savingsGoal) {
        goalInput = String.format(Locale.US, "%.2f", savingsGoal)
    }

    fun showError(message: String) {
        dialogTitle = "Oops"
        dialogMessage = message
        dialogInfoOnly = true
        dialogConfirmLabel = "OK"
        dialogVariant = ConfirmVariant.ACCENT
        dialogAction = { dialogOpen = false }
        dialogOpen = true
    }

    val needed = max(savingsGoal - currentSavings, 0.0)
    val pct = if (savingsGoal > 0.0) {
        min(floor((currentSavings / savingsGoal) * 100.0).toInt(), 100)
    } else {
        0
    }

    val (motivationText, motivationColor) = when {
        pct >= 100 -> "🎉 Goal reached! You actually did it. Nice." to colors.success
        pct >= 50 -> "💪 Halfway there! Keep going." to colors.accent
        pct > 0 -> "🚀 Every peso counts. Don't stop." to colors.textSecondary
        else -> "Set a goal and start saving!" to colors.textSecondary
    }

    val currentLevelXP = BudgetLogic.getCurrentLevelXP(totalXP, level)
    val neededXP = BudgetLogic.xpForNextLevel(level)
    val xpPct = if (neededXP > 0) {
        min(floor((currentLevelXP.toDouble() / neededXP.toDouble()) * 100.0).toInt(), 100)
    } else {
        100
    }
    val nextTitleIdx = min(level + 1, BudgetLogic.TITLES.lastIndex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Toast Notification Banner
        AnimatedVisibility(visible = savingsToast != null) {
            savingsToast?.let { toast ->
                val (bg, border, textColor) = when (toast.variant) {
                    SavingsToastVariant.LEVEL_UP -> Triple(colors.warning, colors.warning, Color(0xFF0F172A))
                    SavingsToastVariant.LEVEL_DOWN -> Triple(colors.danger, colors.danger, Color.White)
                    SavingsToastVariant.XP -> Triple(colors.card, colors.accent, colors.textPrimary)
                    SavingsToastVariant.WITHDRAW -> Triple(colors.card, colors.border, colors.textPrimary)
                }
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(2.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_toast_banner")
                ) {
                    Text(
                        text = toast.message,
                        style = MaterialTheme.typography.titleSmall,
                        color = textColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // NORTH: Full-width XP Bar
        ThemedCard(borderColor = colors.border) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⚡ Experience Points",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.warning
                )
                Text(
                    text = "+1 XP / ₱10 saved • Min +5 XP on deposits of ₱10+",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            BudgetProgressBar(
                progressFraction = xpPct / 100f,
                fillColor = colors.warning,
                overlayText = "$currentLevelXP / $neededXP XP",
                height = 24.dp
            )
        }

        val leftColumn: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Set Savings Goal Card
                ThemedCard(borderColor = colors.accent) {
                    Text(
                        text = "🎯 Set Savings Goal",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = goalInput,
                            onValueChange = { goalInput = it },
                            placeholder = { Text("1000.00") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                                .testTag("savings_goal_input")
                        )
                        Button(
                            onClick = {
                                val parsed = goalInput.trim().toDoubleOrNull()
                                if (parsed == null || parsed <= 0.0) {
                                    showError("Enter a valid savings goal.")
                                } else {
                                    onSetSavingsGoal(parsed)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("set_savings_goal_button")
                        ) {
                            Text("Set Goal")
                        }
                    }
                }

                // Add / Withdraw Savings Card
                ThemedCard(borderColor = colors.success) {
                    Text(
                        text = "💵 Add / Withdraw Savings",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.success
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = depositInput,
                            onValueChange = { depositInput = it },
                            placeholder = { Text("Save ₱0.00", color = colors.textSecondary) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                                .testTag("deposit_amount_input")
                        )
                        Button(
                            onClick = {
                                val parsed = depositInput.trim().toDoubleOrNull()
                                if (parsed == null || parsed <= 0.0) {
                                    showError("Enter a valid amount to save.")
                                } else {
                                    onDepositSavings(parsed)
                                    depositInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.success,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("deposit_savings_button")
                        ) {
                            Text("Add +XP")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = withdrawInput,
                            onValueChange = { withdrawInput = it },
                            placeholder = { Text("Withdraw ₱0.00", color = colors.textSecondary) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                                .testTag("withdraw_amount_input")
                        )
                        Button(
                            onClick = {
                                val parsed = withdrawInput.trim().toDoubleOrNull()
                                if (parsed == null || parsed <= 0.0) {
                                    showError("Enter a valid amount to withdraw.")
                                } else if (parsed > currentSavings) {
                                    showError(
                                        "You only have ${BudgetLogic.formatPeso(currentSavings)} saved. Can't withdraw more than that."
                                    )
                                } else {
                                    dialogTitle = "Confirm Withdrawal"
                                    dialogMessage =
                                        "Withdraw ${BudgetLogic.formatPeso(parsed)} from savings? This will deduct XP."
                                    dialogInfoOnly = false
                                    dialogConfirmLabel = "Withdraw"
                                    dialogVariant = ConfirmVariant.DANGER
                                    dialogAction = {
                                        onWithdrawSavings(parsed)
                                        withdrawInput = ""
                                        dialogOpen = false
                                    }
                                    dialogOpen = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.danger,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("withdraw_savings_button")
                        ) {
                            Text("Withdraw")
                        }
                    }
                }

                // Savings Progress Card
                ThemedCard(borderColor = colors.border) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📈 Savings Progress",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Goal: ${BudgetLogic.formatPeso(savingsGoal)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    BudgetProgressBar(
                        progressFraction = pct / 100f,
                        fillColor = colors.success,
                        overlayText = "$pct% of goal reached",
                        height = 24.dp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = motivationText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = motivationColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BudgetStatCard(
                            title = "Saved",
                            value = BudgetLogic.formatPeso(currentSavings),
                            valueColor = colors.success,
                            modifier = Modifier.weight(1f)
                        )
                        BudgetStatCard(
                            title = "Still Needed",
                            value = BudgetLogic.formatPeso(needed),
                            valueColor = colors.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Saver Rank Badge Card
                ThemedCard(
                    borderColor = if (levelFlash) colors.warning else colors.accent
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "🏆 Saver Rank",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.accent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = "LEVEL $level",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFamily
                                ),
                                color = if (levelFlash) colors.warning else colors.textPrimary
                            )
                            Text(
                                text = BudgetLogic.getRankTitle(level),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.warning
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(
                            color = colors.border,
                            modifier = Modifier.fillMaxWidth(0.75f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$currentLevelXP / $neededXP XP • Total: $totalXP XP • Next: ${BudgetLogic.TITLES[nextTitleIdx]}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        val rightColumn: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "🎯 Savings Goals",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                // Add Goal Form
                ThemedCard(borderColor = colors.accent) {
                    OutlinedTextField(
                        value = goalNameInput,
                        onValueChange = { goalNameInput = it },
                        label = { Text("Goal Name") },
                        placeholder = { Text("e.g. New Phone") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.input,
                            unfocusedContainerColor = colors.input,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_name_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = goalTargetInput,
                            onValueChange = { goalTargetInput = it },
                            label = { Text("Target (₱)") },
                            placeholder = { Text("0.00") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                                .testTag("goal_target_input")
                        )
                        Button(
                            onClick = {
                                val name = goalNameInput.trim()
                                if (name.isEmpty()) {
                                    showError("Enter a name for the goal.")
                                    return@Button
                                }
                                val target = goalTargetInput.trim().toDoubleOrNull()
                                if (target == null || target <= 0.0) {
                                    showError("Enter a valid target amount.")
                                    return@Button
                                }
                                onAddSavingsGoal(name, target)
                                goalNameInput = ""
                                goalTargetInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_goal_button")
                        ) {
                            Text("Add Goal")
                        }
                    }
                }

                // Goals List
                ThemedCard(borderColor = colors.border, backgroundColor = colors.bg) {
                    if (savingsGoals.isEmpty()) {
                        Text(
                            text = "No savings goals yet. Add one above!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            savingsGoals.forEach { goal ->
                                val target = goal.targetAmount
                                val goalPct = if (target > 0.0) {
                                    min(floor((currentSavings / target) * 100.0).toInt(), 100)
                                } else {
                                    0
                                }
                                val canAfford = currentSavings >= target
                                val achieved = goal.achieved

                                val borderCol = when {
                                    achieved -> colors.success
                                    canAfford -> colors.warning
                                    else -> colors.border
                                }
                                val fillCol = when {
                                    achieved -> colors.success
                                    canAfford -> colors.warning
                                    else -> colors.accent
                                }

                                ThemedCard(borderColor = borderCol) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = goal.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (achieved) colors.success else colors.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "Target: ${BudgetLogic.formatPeso(target)}",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFamily
                                            ),
                                            color = colors.textSecondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    BudgetProgressBar(
                                        progressFraction = if (achieved) 1f else goalPct / 100f,
                                        fillColor = fillCol,
                                        overlayText = if (achieved) {
                                            "✅ Goal Achieved!"
                                        } else {
                                            "$goalPct% — ${BudgetLogic.formatPeso(min(currentSavings, target))} of ${BudgetLogic.formatPeso(target)}"
                                        },
                                        height = 22.dp
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (achieved) {
                                            Text(
                                                text = "✅ Achieved",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.success,
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else if (canAfford) {
                                            Button(
                                                onClick = {
                                                    dialogTitle = "Confirm Claim"
                                                    dialogMessage =
                                                        "Claim \"${goal.name}\"? This will deduct ${BudgetLogic.formatPeso(target)} from your savings."
                                                    dialogInfoOnly = false
                                                    dialogConfirmLabel = "Claim"
                                                    dialogVariant = ConfirmVariant.SUCCESS
                                                    dialogAction = {
                                                        onClaimSavingsGoal(goal.id)
                                                        dialogOpen = false
                                                    }
                                                    dialogOpen = true
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = colors.success,
                                                    contentColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("claim_goal_${goal.id}")
                                            ) {
                                                Text("✔ Claim")
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }

                                        Button(
                                            onClick = {
                                                dialogTitle = "Confirm"
                                                dialogMessage = "Remove \"${goal.name}\"?"
                                                dialogInfoOnly = false
                                                dialogConfirmLabel = "Remove"
                                                dialogVariant = ConfirmVariant.DANGER
                                                dialogAction = {
                                                    onRemoveSavingsGoal(goal.id)
                                                    dialogOpen = false
                                                }
                                                dialogOpen = true
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.danger,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("remove_goal_${goal.id}")
                                        ) {
                                            Text("🗑 Remove")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                leftColumn(Modifier.weight(0.42f))
                rightColumn(Modifier.weight(0.58f))
            }
        } else {
            leftColumn(Modifier.fillMaxWidth())
            rightColumn(Modifier.fillMaxWidth())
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
