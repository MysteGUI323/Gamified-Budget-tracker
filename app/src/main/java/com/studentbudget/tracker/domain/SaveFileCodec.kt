package com.studentbudget.tracker.domain

import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.BudgetPeriod
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.model.SavingsGoal
import com.studentbudget.tracker.model.ThemeName
import com.studentbudget.tracker.model.TrackingMode
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Desktop v2.0 / v3.0 compatible `.dat` save serializer and parser.
 */
object SaveFileCodec {
    private val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun serialize(state: AppState): String {
        val lines = mutableListOf(
            "BUDGET=${state.monthlyBudget}",
            "BUDGET_PERIOD=${state.budgetPeriod.label}",
            "NEEDS_PERCENT=${state.needsPercent}",
            "TRACKING_MODE=${state.trackingMode.label}",
            "SAVINGS_GOAL=${state.savingsGoal}",
            "CURRENT_SAVINGS=${state.currentSavings}",
            "TOTAL_XP=${state.totalXP}",
            "LEVEL=${state.level}",
            "THEME=${state.theme.displayName}",
            "EXPENSE_COUNT=${state.expenses.size}"
        )

        state.expenses.forEachIndexed { index, expense ->
            val safeDesc = expense.description.replace("|", "\\|")
            lines.add(
                "EXPENSE_${index}=${expense.date}|${expense.category.displayName}|$safeDesc|${expense.amount}|${expense.needWant.label}"
            )
        }

        lines.add("GOAL_COUNT=${state.savingsGoals.size}")
        state.savingsGoals.forEachIndexed { index, goal ->
            val safeName = goal.name.replace("|", "\\|")
            lines.add("GOAL_${index}=$safeName|${goal.targetAmount}|${goal.achieved}")
        }

        return lines.joinToString("\n") + "\n"
    }

    private fun splitUnescapedPipes(value: String, maxParts: Int): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length && value[i + 1] == '|') {
                current.append('|')
                i += 2
                continue
            }
            if (ch == '|' && parts.size < maxParts - 1) {
                parts.add(current.toString())
                current.clear()
                i++
                continue
            }
            current.append(ch)
            i++
        }
        parts.add(current.toString())
        return parts
    }

    fun parse(content: String): AppState {
        var budgetPeriod = BudgetPeriod.Monthly
        var monthlyBudget = 5000.0
        var needsPercent = 50.0
        var trackingMode = TrackingMode.Basic
        var savingsGoal = 1000.0
        var currentSavings = 0.0
        var totalXP = 0
        var level = 1
        var theme = ThemeName.Dark
        val expenses = mutableListOf<Expense>()
        val savingsGoals = mutableListOf<SavingsGoal>()

        val lines = content.split(Regex("\\r?\\n"))
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val eq = line.indexOf('=')
            if (eq == -1) continue

            val key = line.substring(0, eq).trim()
            val value = line.substring(eq + 1).trim()

            when (key) {
                "BUDGET" -> value.toDoubleOrNull()?.let { if (it >= 0.0) monthlyBudget = it }
                "BUDGET_PERIOD" -> budgetPeriod = BudgetPeriod.fromStringOrMonthly(value)
                "NEEDS_PERCENT" -> value.toDoubleOrNull()?.let { needsPercent = max(0.0, min(100.0, it)) }
                "TRACKING_MODE" -> trackingMode = TrackingMode.fromStringOrBasic(value)
                "SAVINGS_GOAL" -> value.toDoubleOrNull()?.let { if (it > 0.0) savingsGoal = it }
                "CURRENT_SAVINGS" -> value.toDoubleOrNull()?.let { if (it >= 0.0) currentSavings = it }
                "TOTAL_XP" -> value.toIntOrNull()?.let { if (it >= 0) totalXP = it }
                "LEVEL" -> value.toIntOrNull()?.let { if (it >= 1) level = it }
                "THEME" -> {
                    val parsedTheme = ThemeName.entries.firstOrNull { it.displayName == value }
                    if (parsedTheme != null) theme = parsedTheme
                }
                else -> {
                    if (key.startsWith("EXPENSE_")) {
                        val parts = splitUnescapedPipes(value, 5)
                        if (parts.size >= 4) {
                            val date = parts[0].trim()
                            val category = ExpenseCategory.fromStringOrOther(parts[1])
                            val description = parts[2].trim()
                            val amount = parts[3].trim().toDoubleOrNull()
                            val needWant = if (parts.size >= 5) {
                                NeedWant.fromStringOrNeed(parts[4])
                            } else {
                                NeedWant.Need
                            }
                            if (dateRegex.matches(date) && description.isNotEmpty() && amount != null && amount > 0.0) {
                                expenses.add(
                                    Expense(
                                        id = UUID.randomUUID().toString(),
                                        description = description,
                                        amount = amount,
                                        category = category,
                                        date = date,
                                        needWant = needWant
                                    )
                                )
                            }
                        }
                    } else if (key.startsWith("GOAL_")) {
                        val parts = splitUnescapedPipes(value, 3)
                        if (parts.size == 3) {
                            val name = parts[0].trim()
                            val targetAmount = parts[1].trim().toDoubleOrNull()
                            val achieved = parts[2].trim().equals("true", ignoreCase = true)
                            if (name.isNotEmpty() && targetAmount != null && targetAmount > 0.0) {
                                savingsGoals.add(
                                    SavingsGoal(
                                        id = UUID.randomUUID().toString(),
                                        name = name,
                                        targetAmount = targetAmount,
                                        achieved = achieved
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // LEVEL in the file is ignored: always derive it from XP so the two can't disagree.
        level = BudgetLogic.computeLevelFromXP(totalXP)

        return AppState(
            budgetPeriod = budgetPeriod,
            monthlyBudget = monthlyBudget,
            needsPercent = needsPercent,
            trackingMode = trackingMode,
            expenses = expenses,
            savingsGoal = savingsGoal,
            currentSavings = currentSavings,
            savingsGoals = savingsGoals,
            totalXP = totalXP,
            level = level,
            theme = theme
        )
    }
}
