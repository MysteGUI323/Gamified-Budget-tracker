package com.studentbudget.tracker.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import com.studentbudget.tracker.model.BudgetPeriod
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.model.TrackingMode
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.BudgetProgressBar
import com.studentbudget.tracker.ui.components.BudgetStatCard
import com.studentbudget.tracker.ui.components.SpendingDonutChart
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.theme.BudgetTheme
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private data class BudgetStatusInfo(
    val text: String,
    val color: Color
)

@Composable
private fun getStatusInfo(percent: Int, poolName: String): BudgetStatusInfo {
    val colors = BudgetTheme.colors
    return when {
        percent >= 100 -> BudgetStatusInfo(
            text = "⚠ Exceeded prorated $poolName budget.",
            color = colors.danger
        )
        percent >= 80 -> BudgetStatusInfo(
            text = "⚡ Getting close to the $poolName prorated limit.",
            color = colors.warning
        )
        else -> BudgetStatusInfo(
            text = "✅ On track with $poolName budget.",
            color = colors.success
        )
    }
}

@Composable
private fun getBarColor(percent: Int): Color {
    val colors = BudgetTheme.colors
    return when {
        percent >= 100 -> colors.danger
        percent >= 80 -> colors.warning
        else -> colors.success
    }
}

@Composable
fun BudgetScreen(
    expenses: List<Expense>,
    budget: Double,
    budgetPeriod: BudgetPeriod,
    needsPercent: Double,
    trackingMode: TrackingMode,
    isWideScreen: Boolean,
    onSetBudgetConfig: (Double, BudgetPeriod, Double?) -> Unit,
    onSetTrackingMode: (TrackingMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    var selectedPeriod by remember { mutableStateOf(budgetPeriod) }
    var budgetInput by remember { mutableStateOf(String.format(Locale.US, "%.2f", budget)) }
    var needsInput by remember { mutableStateOf(needsPercent.roundToInt().toString()) }
    var periodMenuExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(budget, budgetPeriod, needsPercent) {
        selectedPeriod = budgetPeriod
        budgetInput = String.format(Locale.US, "%.2f", budget)
        needsInput = needsPercent.roundToInt().toString()
    }

    val isAdvanced = trackingMode == TrackingMode.Advanced
    val wantsPercent = 100.0 - needsPercent

    val periodExpenses = remember(expenses, budgetPeriod) {
        BudgetLogic.getPeriodExpenses(expenses, budgetPeriod)
    }
    val spentThisPeriod = remember(periodExpenses) {
        periodExpenses.sumOf { it.amount }
    }
    val needsSpent = remember(periodExpenses) {
        periodExpenses.filter { it.needWant == NeedWant.Need }.sumOf { it.amount }
    }
    val wantsSpent = remember(periodExpenses) {
        periodExpenses.filter { it.needWant == NeedWant.Want }.sumOf { it.amount }
    }

    val elapsed = BudgetLogic.daysElapsed(budgetPeriod)
    val totalDays = BudgetLogic.periodLengthDays(budgetPeriod)
    val dailyRate = if (totalDays > 0) budget / totalDays.toDouble() else 0.0

    val prorated = BudgetLogic.getProratedBudget(budget, budgetPeriod)
    val remainingProrated = prorated - spentThisPeriod
    val dailyAllowance = BudgetLogic.getDailyAllowance(budget, spentThisPeriod, budgetPeriod)
    val basicPct = if (prorated > 0.0) floor((spentThisPeriod / prorated) * 100.0).toInt() else 0

    // Needs & Wants pools
    val needsBudget = budget * (needsPercent / 100.0)
    val wantsBudget = budget * (wantsPercent / 100.0)

    val needsProrated = BudgetLogic.getProratedBudget(needsBudget, budgetPeriod)
    val needsRemaining = needsProrated - needsSpent
    val needsDailyAllowance = BudgetLogic.getDailyAllowance(needsBudget, needsSpent, budgetPeriod)
    val needsPct = if (needsProrated > 0.0) floor((needsSpent / needsProrated) * 100.0).toInt() else 0

    val wantsProrated = BudgetLogic.getProratedBudget(wantsBudget, budgetPeriod)
    val wantsRemaining = wantsProrated - wantsSpent
    val wantsDailyAllowance = BudgetLogic.getDailyAllowance(wantsBudget, wantsSpent, budgetPeriod)
    val wantsPct = if (wantsProrated > 0.0) floor((wantsSpent / wantsProrated) * 100.0).toInt() else 0

    val hintElapsed = BudgetLogic.daysElapsed(selectedPeriod)
    val hintTotalDays = BudgetLogic.periodLengthDays(selectedPeriod)

    fun submitBudget() {
        val parsedBudget = budgetInput.trim().toDoubleOrNull()
        if (parsedBudget == null || parsedBudget <= 0.0) {
            errorMsg = if (isAdvanced) {
                "Enter a valid budget amount and needs % (0-100)."
            } else {
                "Enter a valid budget amount."
            }
            return
        }
        if (isAdvanced) {
            val parsedNeeds = needsInput.trim().toDoubleOrNull()
            if (parsedNeeds == null || parsedNeeds < 0.0 || parsedNeeds > 100.0) {
                errorMsg = "Enter a valid budget amount and needs % (0-100)."
                return
            }
            onSetBudgetConfig(parsedBudget, selectedPeriod, parsedNeeds)
        } else {
            onSetBudgetConfig(parsedBudget, selectedPeriod, null)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Budget Settings Card
        ThemedCard(borderColor = colors.accent) {
            Text(
                text = "💰 Budget Settings",
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { periodMenuExpanded = true },
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.input,
                            contentColor = colors.textPrimary
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("budget_period_button")
                    ) {
                        Text(selectedPeriod.label, modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select budget period"
                        )
                    }

                    DropdownMenu(
                        expanded = periodMenuExpanded,
                        onDismissRequest = { periodMenuExpanded = false },
                        modifier = Modifier.background(colors.card)
                    ) {
                        BudgetPeriod.entries.forEach { period ->
                            DropdownMenuItem(
                                text = { Text(period.label, color = colors.textPrimary) },
                                onClick = {
                                    selectedPeriod = period
                                    periodMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = budgetInput,
                    onValueChange = { budgetInput = it },
                    label = { Text("Budget (₱)") },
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
                        .weight(1.3f)
                        .testTag("budget_amount_input")
                )
            }

            if (isAdvanced) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = needsInput,
                    onValueChange = { needsInput = it },
                    label = { Text("Needs % (rest = Wants)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                        .testTag("needs_percent_input")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Day $hintElapsed of $hintTotalDays in current ${selectedPeriod.label.lowercase()} — budget resets to 0 on period change",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Button(
                    onClick = { submitBudget() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("set_budget_button")
                ) {
                    Text("Set Budget")
                }
            }
        }

        // Mode Toggle & Chart + Stats
        val leftColumn: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpendingDonutChart(expenses = expenses)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSetTrackingMode(TrackingMode.Basic) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!isAdvanced) colors.accent else colors.border,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tracking_mode_basic_button")
                    ) {
                        Text("Basic")
                    }

                    Button(
                        onClick = { onSetTrackingMode(TrackingMode.Advanced) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAdvanced) colors.accent else colors.border,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tracking_mode_advanced_button")
                    ) {
                        Text("Advanced")
                    }
                }
            }
        }

        val rightColumn: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isAdvanced) {
                            "${budgetPeriod.label} Budget: ${BudgetLogic.formatPeso(budget)} (Day $elapsed of $totalDays) — Needs: ${needsPercent.roundToInt()}% / Wants: ${wantsPercent.roundToInt()}%"
                        } else {
                            "${budgetPeriod.label} Budget: ${BudgetLogic.formatPeso(budget)} (Day $elapsed of $totalDays)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Daily rate: ${BudgetLogic.formatPeso(dailyRate)} • Prorated budget for today: ${BudgetLogic.formatPeso(prorated)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                if (!isAdvanced) {
                    val basicStatus = getStatusInfo(basicPct, budgetPeriod.label.lowercase())
                    BudgetProgressBar(
                        progressFraction = basicPct / 100f,
                        fillColor = getBarColor(basicPct),
                        overlayText = "$basicPct% of prorated budget used",
                        height = 28.dp
                    )
                    Text(
                        text = basicStatus.text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = basicStatus.color,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    StatCardGrid(
                        shouldHaveSpent = prorated,
                        actuallySpent = spentThisPeriod,
                        todaysBuffer = max(remainingProrated, 0.0),
                        safeToSpend = dailyAllowance
                    )
                } else {
                    val advTotalStatus = getStatusInfo(basicPct, "total ${budgetPeriod.label.lowercase()}")
                    BudgetProgressBar(
                        progressFraction = basicPct / 100f,
                        fillColor = getBarColor(basicPct),
                        overlayText = "$basicPct% of total prorated budget used",
                        height = 28.dp
                    )
                    Text(
                        text = advTotalStatus.text,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = advTotalStatus.color,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // NEEDS Pool Card
                    val needsStatus = getStatusInfo(needsPct, "needs")
                    ThemedCard(borderColor = colors.accent) {
                        Text(
                            text = "🏠 NEEDS",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.accent
                        )
                        Text(
                            text = "Expenses tagged as Need",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        BudgetProgressBar(
                            progressFraction = needsPct / 100f,
                            fillColor = getBarColor(needsPct),
                            overlayText = "$needsPct% of needs prorated budget used",
                            height = 24.dp,
                            trackColor = colors.bg
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = needsStatus.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = needsStatus.color
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        StatCardGrid(
                            shouldHaveSpent = needsProrated,
                            actuallySpent = needsSpent,
                            todaysBuffer = max(needsRemaining, 0.0),
                            safeToSpend = needsDailyAllowance
                        )
                    }

                    // WANTS Pool Card
                    val wantsStatus = getStatusInfo(wantsPct, "wants")
                    ThemedCard(borderColor = colors.warning) {
                        Text(
                            text = "🎉 WANTS",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.warning
                        )
                        Text(
                            text = "Expenses tagged as Want",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        BudgetProgressBar(
                            progressFraction = wantsPct / 100f,
                            fillColor = getBarColor(wantsPct),
                            overlayText = "$wantsPct% of wants prorated budget used",
                            height = 24.dp,
                            trackColor = colors.bg
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = wantsStatus.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = wantsStatus.color
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        StatCardGrid(
                            shouldHaveSpent = wantsProrated,
                            actuallySpent = wantsSpent,
                            todaysBuffer = max(wantsRemaining, 0.0),
                            safeToSpend = wantsDailyAllowance
                        )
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
                leftColumn(Modifier.weight(0.38f))
                rightColumn(Modifier.weight(0.62f))
            }
        } else {
            leftColumn(Modifier.fillMaxWidth())
            rightColumn(Modifier.fillMaxWidth())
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

@Composable
private fun StatCardGrid(
    shouldHaveSpent: Double,
    actuallySpent: Double,
    todaysBuffer: Double,
    safeToSpend: Double
) {
    val colors = BudgetTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BudgetStatCard(
                title = "Should've Spent",
                value = BudgetLogic.formatPeso(shouldHaveSpent),
                valueColor = colors.accent,
                modifier = Modifier.weight(1f)
            )
            BudgetStatCard(
                title = "Actually Spent",
                value = BudgetLogic.formatPeso(actuallySpent),
                valueColor = colors.danger,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BudgetStatCard(
                title = "Today's Buffer",
                value = BudgetLogic.formatPeso(todaysBuffer),
                valueColor = colors.success,
                modifier = Modifier.weight(1f)
            )
            BudgetStatCard(
                title = "Safe to Spend",
                value = BudgetLogic.formatPeso(safeToSpend),
                valueColor = colors.warning,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
