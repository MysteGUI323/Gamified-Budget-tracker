package com.studentbudget.tracker.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.domain.Gamification
import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.BudgetPeriod
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.model.TrackingMode
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.BudgetProgressBar
import com.studentbudget.tracker.ui.components.BudgetStatCard
import com.studentbudget.tracker.ui.components.ExpenseEditorDialog
import com.studentbudget.tracker.ui.components.ExpenseListItem
import com.studentbudget.tracker.ui.components.PlayerCard
import com.studentbudget.tracker.ui.components.SectionHeader
import com.studentbudget.tracker.ui.components.SegmentedToggle
import com.studentbudget.tracker.ui.components.SpendingDonutChart
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.components.XpProgress
import com.studentbudget.tracker.ui.components.budgetTextFieldColors
import com.studentbudget.tracker.ui.components.filledButtonColors
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import java.time.LocalDate
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/** Spending numbers for one budget pool (total, needs or wants). */
private data class PoolMetrics(
    val budget: Double,
    val spent: Double,
    val prorated: Double,
    val dailyAllowance: Double,
    val percentUsed: Int
) {
    val buffer: Double get() = max(prorated - spent, 0.0)

    companion object {
        fun of(budget: Double, spent: Double, period: BudgetPeriod): PoolMetrics {
            val prorated = BudgetLogic.getProratedBudget(budget, period)
            return PoolMetrics(
                budget = budget,
                spent = spent,
                prorated = prorated,
                dailyAllowance = BudgetLogic.getDailyAllowance(budget, spent, period),
                percentUsed = if (prorated > 0.0) floor((spent / prorated) * 100.0).toInt() else 0
            )
        }
    }
}

@Composable
private fun statusColor(percent: Int): Color {
    val colors = BudgetTheme.colors
    return when {
        percent >= 100 -> colors.danger
        percent >= 80 -> colors.warning
        else -> colors.success
    }
}

internal fun periodNoun(period: BudgetPeriod): String = when (period) {
    BudgetPeriod.Weekly -> "week"
    BudgetPeriod.Monthly -> "month"
    BudgetPeriod.Yearly -> "year"
}

private fun statusText(percent: Int, pool: String): String = when {
    percent >= 100 -> "Over your $pool budget for today. Ease up a bit."
    percent >= 80 -> "Getting close to your $pool limit for today."
    else -> "On track with your $pool budget."
}

@Composable
fun HomeScreen(
    state: AppState,
    levelFlash: Boolean,
    isWideScreen: Boolean,
    onOpenSavings: () -> Unit,
    onOpenExpenses: () -> Unit,
    onAddExpense: (String, Double, ExpenseCategory, NeedWant, String) -> Unit,
    onSetBudgetConfig: (Double, BudgetPeriod, Double?) -> Unit,
    onSetTrackingMode: (TrackingMode) -> Unit,
    onSetNoSpendToday: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    var addOpen by remember { mutableStateOf(false) }
    var budgetSheetOpen by remember { mutableStateOf(false) }

    val period = state.budgetPeriod
    val isAdvanced = state.trackingMode == TrackingMode.Advanced
    val periodExpenses = remember(state.expenses, period) {
        BudgetLogic.getPeriodExpenses(state.expenses, period)
    }
    val total = remember(periodExpenses, state.monthlyBudget, period) {
        PoolMetrics.of(state.monthlyBudget, periodExpenses.sumOf { it.amount }, period)
    }
    val needs = remember(periodExpenses, state.monthlyBudget, state.needsPercent, period) {
        PoolMetrics.of(
            state.monthlyBudget * (state.needsPercent / 100.0),
            periodExpenses.filter { it.needWant == NeedWant.Need }.sumOf { it.amount },
            period
        )
    }
    val wants = remember(periodExpenses, state.monthlyBudget, state.needsPercent, period) {
        PoolMetrics.of(
            state.monthlyBudget * ((100.0 - state.needsPercent) / 100.0),
            periodExpenses.filter { it.needWant == NeedWant.Want }.sumOf { it.amount },
            period
        )
    }
    val recentExpenses = remember(state.expenses) {
        state.expenses.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<Expense>> { it.value.date }
                    .thenByDescending { it.index }
            )
            .take(4)
            .map { it.value }
    }
    val xp = remember(state.totalXP, state.level) { XpProgress.from(state.totalXP, state.level) }
    val todayIso = LocalDate.now().toString()
    val streak = remember(state.expenses, state.noSpendDays) {
        Gamification.loggingStreak(state.expenses, noSpendDays = state.noSpendDays)
    }
    val spentToday = remember(state.expenses, todayIso) { state.expenses.any { it.date == todayIso } }
    val noSpendToday = todayIso in state.noSpendDays
    val loggedToday = spentToday || noSpendToday
    val elapsed = BudgetLogic.daysElapsed(period)
    val totalDays = BudgetLogic.periodLengthDays(period)

    val playerCard: @Composable () -> Unit = {
        PlayerCard(
            progress = xp,
            highlighted = levelFlash,
            subtitle = "Saved ${BudgetLogic.formatPeso(state.currentSavings)} of ${BudgetLogic.formatPeso(state.savingsGoal)}",
            onClick = onOpenSavings
        )
    }

    val streakCard: @Composable () -> Unit = {
        ThemedCard(
            contentPadding = PaddingValues(14.dp),
            borderColor = if (streak > 0) colors.warning.copy(alpha = 0.5f) else colors.border,
            modifier = Modifier.testTag("home_streak_card")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = if (streak > 0) "🔥" else "🧊", fontSize = 28.sp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (streak == 1) "1-day streak" else "$streak-day streak",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = when {
                            noSpendToday -> "🧘 No-spend day ✓ Nice discipline!"
                            spentToday -> "Logged today ✓ See you tomorrow!"
                            streak > 0 -> "Log an expense today to keep it going."
                            else -> "Log an expense to start a streak."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (loggedToday) colors.success else colors.textSecondary
                    )
                }
                when {
                    noSpendToday -> TextButton(
                        onClick = { onSetNoSpendToday(false) },
                        modifier = Modifier.testTag("undo_no_spend_button")
                    ) {
                        Text("Undo", color = colors.textSecondary)
                    }
                    !spentToday -> OutlinedButton(
                        onClick = { onSetNoSpendToday(true) },
                        border = BorderStroke(1.dp, colors.success.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.success),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("no_spend_today_button")
                    ) {
                        Text("No spend today", style = MaterialTheme.typography.labelMedium)
                    }
                    else -> {}
                }
            }
        }
    }

    val budgetCard: @Composable () -> Unit = {
        val pctColor = statusColor(total.percentUsed)
        ThemedCard(modifier = Modifier.testTag("home_budget_card")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${period.label} budget • Day $elapsed of $totalDays",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "Safe to spend today",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                }
                IconButton(
                    onClick = { budgetSheetOpen = true },
                    modifier = Modifier.testTag("edit_budget_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit budget",
                        tint = colors.textSecondary
                    )
                }
            }
            Text(
                text = BudgetLogic.formatPeso(total.dailyAllowance),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily),
                color = pctColor,
                modifier = Modifier.testTag("home_daily_allowance")
            )
            Spacer(modifier = Modifier.height(12.dp))
            BudgetProgressBar(
                progressFraction = total.percentUsed / 100f,
                fillColor = pctColor,
                overlayText = "${total.percentUsed}% of today's budget used",
                height = 24.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = statusText(total.percentUsed, period.label.lowercase()),
                style = MaterialTheme.typography.bodySmall,
                color = pctColor
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BudgetStatCard(
                    title = "Spent",
                    value = BudgetLogic.formatPeso(total.spent),
                    valueColor = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                BudgetStatCard(
                    title = "Budget so far",
                    value = BudgetLogic.formatPeso(total.prorated),
                    valueColor = colors.accent,
                    modifier = Modifier.weight(1f)
                )
                BudgetStatCard(
                    title = "Buffer",
                    value = BudgetLogic.formatPeso(total.buffer),
                    valueColor = colors.success,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${BudgetLogic.formatPeso(state.monthlyBudget)} per ${periodNoun(period)}" +
                    if (isAdvanced) " • ${state.needsPercent.roundToInt()}% needs / ${(100 - state.needsPercent).roundToInt()}% wants" else "",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }

    val addButton: @Composable () -> Unit = {
        Button(
            onClick = { addOpen = true },
            colors = filledButtonColors(colors.accent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("home_add_expense_button")
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add expense", style = MaterialTheme.typography.titleSmall)
        }
    }

    val poolsSection: @Composable () -> Unit = {
        if (isAdvanced) {
            SectionHeader(title = "Needs & wants")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PoolCard(
                    title = "🏠 Needs",
                    metrics = needs,
                    modifier = Modifier.weight(1f)
                )
                PoolCard(
                    title = "🎉 Wants",
                    metrics = wants,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    val recentSection: @Composable () -> Unit = {
        SectionHeader(title = "Recent", actionLabel = "See all", onAction = onOpenExpenses)
        ThemedCard(contentPadding = PaddingValues(6.dp)) {
            if (recentExpenses.isEmpty()) {
                Text(
                    text = "No expenses yet. Tap \"Add expense\" to log your first one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            } else {
                recentExpenses.forEach { expense ->
                    ExpenseListItem(expense = expense, onClick = onOpenExpenses)
                }
            }
        }
    }

    val breakdownSection: @Composable () -> Unit = {
        SectionHeader(title = "This ${periodNoun(period)}")
        SpendingDonutChart(expenses = periodExpenses)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isWideScreen) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    playerCard()
                    streakCard()
                    budgetCard()
                    addButton()
                    poolsSection()
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    recentSection()
                    breakdownSection()
                }
            }
        } else {
            playerCard()
            streakCard()
            budgetCard()
            addButton()
            poolsSection()
            recentSection()
            breakdownSection()
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    ExpenseEditorDialog(
        open = addOpen,
        editing = null,
        onDismiss = { addOpen = false },
        onSave = { desc, amount, category, needWant, date ->
            onAddExpense(desc, amount, category, needWant, date)
            addOpen = false
        }
    )

    if (budgetSheetOpen) {
        EditBudgetSheet(
            budget = state.monthlyBudget,
            period = period,
            needsPercent = state.needsPercent,
            trackingMode = state.trackingMode,
            onDismiss = { budgetSheetOpen = false },
            onSave = { amount, newPeriod, newNeeds, mode ->
                onSetTrackingMode(mode)
                onSetBudgetConfig(amount, newPeriod, newNeeds)
                budgetSheetOpen = false
            }
        )
    }
}

@Composable
private fun PoolCard(
    title: String,
    metrics: PoolMetrics,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    val color = statusColor(metrics.percentUsed)
    ThemedCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = BudgetLogic.formatPeso(metrics.dailyAllowance),
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = color
        )
        Text(
            text = "safe today",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        BudgetProgressBar(
            progressFraction = metrics.percentUsed / 100f,
            fillColor = color,
            overlayText = "${metrics.percentUsed}%",
            height = 18.dp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Spent ${BudgetLogic.formatPeso(metrics.spent)}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
        Text(
            text = "Buffer ${BudgetLogic.formatPeso(metrics.buffer)}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditBudgetSheet(
    budget: Double,
    period: BudgetPeriod,
    needsPercent: Double,
    trackingMode: TrackingMode,
    onDismiss: () -> Unit,
    onSave: (Double, BudgetPeriod, Double?, TrackingMode) -> Unit
) {
    val colors = BudgetTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedPeriod by remember { mutableStateOf(period) }
    var selectedMode by remember { mutableStateOf(trackingMode) }
    var budgetInput by remember { mutableStateOf(String.format(Locale.US, "%.2f", budget)) }
    var needsInput by remember { mutableStateOf(needsPercent.roundToInt().toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val parsedBudget = budgetInput.trim().toDoubleOrNull()
        if (parsedBudget == null || parsedBudget <= 0.0) {
            errorMsg = "Enter a valid budget amount."
            return
        }
        if (selectedMode == TrackingMode.Advanced) {
            val parsedNeeds = needsInput.trim().toDoubleOrNull()
            if (parsedNeeds == null || parsedNeeds < 0.0 || parsedNeeds > 100.0) {
                errorMsg = "Needs % must be between 0 and 100."
                return
            }
            onSave(parsedBudget, selectedPeriod, parsedNeeds, selectedMode)
        } else {
            onSave(parsedBudget, selectedPeriod, null, selectedMode)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Edit budget",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )

            Text("Period", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            SegmentedToggle(
                options = BudgetPeriod.entries.toList(),
                selected = selectedPeriod,
                label = { it.label },
                onSelect = { selectedPeriod = it },
                testTagPrefix = "budget_period"
            )

            OutlinedTextField(
                value = budgetInput,
                onValueChange = { budgetInput = it },
                label = { Text("${selectedPeriod.label} budget (₱)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = budgetTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_amount_input")
            )

            Text("Tracking mode", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            SegmentedToggle(
                options = TrackingMode.entries.toList(),
                selected = selectedMode,
                label = { it.label },
                onSelect = { selectedMode = it },
                testTagPrefix = "tracking_mode"
            )
            Text(
                text = if (selectedMode == TrackingMode.Basic) {
                    "One budget for everything."
                } else {
                    "Split your budget into Needs and Wants pools."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            if (selectedMode == TrackingMode.Advanced) {
                OutlinedTextField(
                    value = needsInput,
                    onValueChange = { needsInput = it },
                    label = { Text("Needs % (the rest goes to Wants)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = budgetTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("needs_percent_input")
                )
            }

            Text(
                text = "Spending resets at the start of each ${periodNoun(selectedPeriod)}.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            Button(
                onClick = { submit() },
                colors = filledButtonColors(colors.accent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("set_budget_button")
            ) {
                Text("Save budget", fontWeight = FontWeight.Bold)
            }
        }
    }

    BudgetConfirmDialog(
        open = errorMsg != null,
        title = "Oops",
        message = errorMsg ?: "",
        infoOnly = true,
        onConfirm = { errorMsg = null },
        onDismiss = { errorMsg = null }
    )
}
