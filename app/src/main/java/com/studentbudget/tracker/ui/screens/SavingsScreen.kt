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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studentbudget.tracker.domain.Achievement
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.domain.Gamification
import com.studentbudget.tracker.model.SavingsGoal
import com.studentbudget.tracker.ui.SavingsToast
import com.studentbudget.tracker.ui.SavingsToastVariant
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.BudgetProgressBar
import com.studentbudget.tracker.ui.components.ConfirmVariant
import com.studentbudget.tracker.ui.components.PlayerCard
import com.studentbudget.tracker.ui.components.RankBadge
import com.studentbudget.tracker.ui.components.SectionHeader
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.components.XpProgress
import com.studentbudget.tracker.ui.components.budgetTextFieldColors
import com.studentbudget.tracker.ui.components.filledButtonColors
import com.studentbudget.tracker.ui.components.onColorFor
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
    unlockedAchievements: Set<String>,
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
    var amountInput by remember { mutableStateOf("") }
    var editGoalOpen by remember { mutableStateOf(false) }
    var newGoalOpen by remember { mutableStateOf(false) }

    var dialogOpen by remember { mutableStateOf(false) }
    var dialogTitle by remember { mutableStateOf("") }
    var dialogMessage by remember { mutableStateOf("") }
    var dialogInfoOnly by remember { mutableStateOf(true) }
    var dialogConfirmLabel by remember { mutableStateOf("OK") }
    var dialogVariant by remember { mutableStateOf(ConfirmVariant.ACCENT) }
    var dialogAction by remember { mutableStateOf<() -> Unit>({}) }

    fun showError(message: String) {
        dialogTitle = "Oops"
        dialogMessage = message
        dialogInfoOnly = true
        dialogConfirmLabel = "OK"
        dialogVariant = ConfirmVariant.ACCENT
        dialogAction = { dialogOpen = false }
        dialogOpen = true
    }

    fun confirm(title: String, message: String, label: String, variant: ConfirmVariant, action: () -> Unit) {
        dialogTitle = title
        dialogMessage = message
        dialogInfoOnly = false
        dialogConfirmLabel = label
        dialogVariant = variant
        dialogAction = {
            action()
            dialogOpen = false
        }
        dialogOpen = true
    }

    val xp = remember(totalXP, level) { XpProgress.from(totalXP, level) }
    val needed = max(savingsGoal - currentSavings, 0.0)
    val pct = if (savingsGoal > 0.0) min(floor((currentSavings / savingsGoal) * 100.0).toInt(), 100) else 0
    val (motivationText, motivationColor) = when {
        pct >= 100 -> "🎉 Goal reached! You actually did it." to colors.success
        pct >= 50 -> "💪 Halfway there. Keep going!" to colors.accent
        pct > 0 -> "🚀 Every peso counts. Don't stop." to colors.textSecondary
        else -> "Make your first deposit to start earning XP." to colors.textSecondary
    }

    val toastBanner: @Composable () -> Unit = {
        AnimatedVisibility(visible = savingsToast != null) {
            savingsToast?.let { toast ->
                val bg = when (toast.variant) {
                    SavingsToastVariant.LEVEL_UP -> colors.xp
                    SavingsToastVariant.LEVEL_DOWN -> colors.danger
                    SavingsToastVariant.XP -> colors.xp.copy(alpha = 0.18f)
                    SavingsToastVariant.WITHDRAW -> colors.cardAlt
                }
                val fg = when (toast.variant) {
                    SavingsToastVariant.LEVEL_UP, SavingsToastVariant.LEVEL_DOWN -> onColorFor(bg)
                    else -> colors.textPrimary
                }
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_toast_banner")
                ) {
                    Text(
                        text = toast.message,
                        style = MaterialTheme.typography.titleSmall,
                        color = fg,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }

    val playerSection: @Composable () -> Unit = {
        PlayerCard(
            progress = xp,
            highlighted = levelFlash,
            subtitle = "Total ${xp.totalXP} XP earned"
        )
        RankRoad(currentLevel = level)
        Text(
            text = "⚡ +1 XP per ₱10 saved (min +5 on deposits of ₱10+) • Withdrawals cost 1 XP per ₱1",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    val savingsCard: @Composable () -> Unit = {
        ThemedCard(modifier = Modifier.testTag("savings_card")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Total saved",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Text(
                        text = BudgetLogic.formatPeso(currentSavings),
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = colors.success,
                        modifier = Modifier.testTag("current_savings_text")
                    )
                }
                IconButton(
                    onClick = { editGoalOpen = true },
                    modifier = Modifier.testTag("edit_savings_goal_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit savings goal", tint = colors.textSecondary)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            BudgetProgressBar(
                progressFraction = pct / 100f,
                fillColor = colors.success,
                overlayText = "$pct% of goal",
                height = 22.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Goal ${BudgetLogic.formatPeso(savingsGoal)} • ${BudgetLogic.formatPeso(needed)} to go",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Text(
                text = motivationText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = motivationColor
            )

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Amount (₱)") },
                placeholder = { Text("0.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = budgetTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("savings_amount_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val parsed = amountInput.trim().toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            showError("Enter a valid amount to save.")
                        } else {
                            onDepositSavings(parsed)
                            amountInput = ""
                        }
                    },
                    colors = filledButtonColors(colors.success),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("deposit_savings_button")
                ) {
                    Text("Save  +XP", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        val parsed = amountInput.trim().toDoubleOrNull() ?: 0.0
                        when {
                            parsed <= 0.0 -> showError("Enter a valid amount to withdraw.")
                            parsed > currentSavings -> showError(
                                "You only have ${BudgetLogic.formatPeso(currentSavings)} saved."
                            )
                            else -> confirm(
                                title = "Withdraw ${BudgetLogic.formatPeso(parsed)}?",
                                message = "This costs ${max(1, floor(parsed).toInt())} XP and may drop your level.",
                                label = "Withdraw",
                                variant = ConfirmVariant.DANGER
                            ) {
                                onWithdrawSavings(parsed)
                                amountInput = ""
                            }
                        }
                    },
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("withdraw_savings_button")
                ) {
                    Text("Withdraw")
                }
            }
        }
    }

    val goalsSection: @Composable () -> Unit = {
        SectionHeader(
            title = "Goals",
            actionLabel = "+ New goal",
            onAction = { newGoalOpen = true }
        )
        if (savingsGoals.isEmpty()) {
            ThemedCard {
                Text(
                    text = "🎯 No goals yet. Add something you're saving for, like a new phone or a trip.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        } else {
            savingsGoals.forEach { goal ->
                GoalCard(
                    goal = goal,
                    currentSavings = currentSavings,
                    onClaim = {
                        confirm(
                            title = "Claim \"${goal.name}\"?",
                            message = "${BudgetLogic.formatPeso(goal.targetAmount)} will be taken from your savings.",
                            label = "Claim",
                            variant = ConfirmVariant.SUCCESS
                        ) { onClaimSavingsGoal(goal.id) }
                    },
                    onRemove = {
                        confirm(
                            title = "Remove \"${goal.name}\"?",
                            message = "Your savings won't change.",
                            label = "Remove",
                            variant = ConfirmVariant.DANGER
                        ) { onRemoveSavingsGoal(goal.id) }
                    }
                )
            }
        }
    }

    val achievementsSection: @Composable () -> Unit = {
        val unlockedCount = Gamification.ACHIEVEMENTS.count { it.id in unlockedAchievements }
        SectionHeader(title = "Achievements · $unlockedCount/${Gamification.ACHIEVEMENTS.size}")
        ThemedCard(contentPadding = PaddingValues(12.dp), modifier = Modifier.testTag("achievements_card")) {
            Gamification.ACHIEVEMENTS.chunked(2).forEachIndexed { index, pair ->
                if (index > 0) Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { achievement ->
                        AchievementTile(
                            achievement = achievement,
                            unlocked = achievement.id in unlockedAchievements,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        toastBanner()
        if (isWideScreen) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    playerSection()
                    savingsCard()
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    goalsSection()
                    achievementsSection()
                }
            }
        } else {
            playerSection()
            savingsCard()
            goalsSection()
            achievementsSection()
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (editGoalOpen) {
        AmountDialog(
            title = "Savings goal",
            initialAmount = String.format(Locale.US, "%.2f", savingsGoal),
            confirmLabel = "Save",
            onDismiss = { editGoalOpen = false },
            onConfirm = { _, amount ->
                onSetSavingsGoal(amount)
                editGoalOpen = false
            }
        )
    }

    if (newGoalOpen) {
        AmountDialog(
            title = "New goal",
            initialAmount = "",
            confirmLabel = "Add goal",
            askName = true,
            onDismiss = { newGoalOpen = false },
            onConfirm = { name, amount ->
                onAddSavingsGoal(name, amount)
                newGoalOpen = false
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

@Composable
private fun AchievementTile(
    achievement: Achievement,
    unlocked: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    Surface(
        color = if (unlocked) colors.xp.copy(alpha = 0.12f) else colors.cardAlt,
        shape = RoundedCornerShape(14.dp),
        border = if (unlocked) BorderStroke(1.dp, colors.xp.copy(alpha = 0.5f)) else null,
        modifier = modifier.testTag("achievement_${achievement.id}")
    ) {
        Column(
            modifier = Modifier
                .padding(10.dp)
                .alpha(if (unlocked) 1f else 0.55f)
        ) {
            Text(text = if (unlocked) achievement.emoji else "🔒", fontSize = 24.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = achievement.title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = achievement.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (unlocked) "✓ Unlocked" else "+${achievement.xpReward} XP",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (unlocked) colors.success else colors.xp
            )
        }
    }
}

/** Horizontal strip of every rank, with locked ranks greyed out. */
@Composable
private fun RankRoad(currentLevel: Int) {
    val colors = BudgetTheme.colors
    val maxLevel = BudgetLogic.TITLES.lastIndex
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = max(currentLevel - 2, 0))
    ThemedCard(contentPadding = PaddingValues(vertical = 14.dp)) {
        Text(
            text = "RANK ROAD",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("rank_road")
        ) {
            items((1..maxLevel).toList()) { lvl ->
                val locked = lvl > currentLevel
                val current = lvl == currentLevel
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(76.dp)
                ) {
                    RankBadge(level = lvl, size = 52.dp, locked = locked, highlighted = current)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Lv $lvl",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (current) colors.xp else colors.textSecondary
                    )
                    Text(
                        text = BudgetLogic.TITLES[lvl],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (locked) colors.textSecondary else colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalCard(
    goal: SavingsGoal,
    currentSavings: Double,
    onClaim: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = BudgetTheme.colors
    val target = goal.targetAmount
    val goalPct = if (target > 0.0) min(floor((currentSavings / target) * 100.0).toInt(), 100) else 0
    val canAfford = currentSavings >= target
    val achieved = goal.achieved
    val accent = when {
        achieved -> colors.success
        canAfford -> colors.xp
        else -> colors.accent
    }

    ThemedCard(
        borderColor = if (achieved || canAfford) accent.copy(alpha = 0.6f) else colors.border,
        modifier = Modifier.testTag("goal_card_${goal.id}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = BudgetLogic.formatPeso(target),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = colors.textSecondary
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("remove_goal_${goal.id}")
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Remove goal", tint = colors.textSecondary)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        BudgetProgressBar(
            progressFraction = if (achieved) 1f else goalPct / 100f,
            fillColor = accent,
            overlayText = if (achieved) "✅ Claimed" else "$goalPct%",
            height = 18.dp
        )
        Spacer(modifier = Modifier.height(10.dp))
        when {
            achieved -> Text(
                text = "🏁 Goal achieved. Nice work!",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.success
            )
            canAfford -> Button(
                onClick = onClaim,
                colors = filledButtonColors(colors.xp),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .testTag("claim_goal_${goal.id}")
            ) {
                Text("🎁 Claim goal", fontWeight = FontWeight.Bold)
            }
            else -> Text(
                text = "${BudgetLogic.formatPeso(target - currentSavings)} more to unlock",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.testTag("goal_shortfall_${goal.id}")
            )
        }
    }
}

/** Dialog asking for an amount, and optionally a name. */
@Composable
private fun AmountDialog(
    title: String,
    initialAmount: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double) -> Unit,
    askName: Boolean = false
) {
    val colors = BudgetTheme.colors
    var nameInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf(initialAmount) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (askName) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Name") },
                        placeholder = { Text("e.g. New phone") },
                        singleLine = true,
                        colors = budgetTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_name_input")
                    )
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Target (₱)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = budgetTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_target_input")
                )
                if (error != null) {
                    Text(error ?: "", style = MaterialTheme.typography.bodySmall, color = colors.danger)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val name = nameInput.trim()
                    val amount = amountInput.trim().toDoubleOrNull() ?: 0.0
                    if (askName && name.isEmpty()) {
                        error = "Give the goal a name."
                    } else if (amount <= 0.0) {
                        error = "Enter a valid amount."
                    } else {
                        onConfirm(name, amount)
                    }
                },
                colors = filledButtonColors(colors.accent),
                modifier = Modifier.testTag("amount_dialog_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}
