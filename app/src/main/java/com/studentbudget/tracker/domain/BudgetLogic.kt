package com.studentbudget.tracker.domain

import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.BudgetPeriod
import com.studentbudget.tracker.model.DailySpendingPoint
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

object BudgetLogic {
    val TITLES = listOf(
        "",
        "Broke Boy",
        "Budget Apprentice",
        "Penny Pincher",
        "Frugal Warrior",
        "Savings Knight",
        "Money Mage",
        "Budget Royalty",
        "Wealth Sage",
        "Diamond Saver",
        "Financial Legend"
    )

    private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val displayDateFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    fun todayISO(now: LocalDate = LocalDate.now()): String = now.format(isoFormatter)

    fun formatExpenseDate(iso: String): String {
        return try {
            LocalDate.parse(iso, isoFormatter).format(displayDateFormatter)
        } catch (_: Exception) {
            iso
        }
    }

    fun daysElapsed(period: BudgetPeriod, now: LocalDate = LocalDate.now()): Int {
        return when (period) {
            BudgetPeriod.Weekly -> now.dayOfWeek.value // Monday=1 .. Sunday=7
            BudgetPeriod.Yearly -> now.dayOfYear
            BudgetPeriod.Monthly -> now.dayOfMonth
        }
    }

    fun getPeriodStartISO(period: BudgetPeriod, now: LocalDate = LocalDate.now()): String {
        val start = when (period) {
            BudgetPeriod.Weekly -> now.minusDays((now.dayOfWeek.value - 1).toLong())
            BudgetPeriod.Yearly -> LocalDate.of(now.year, 1, 1)
            BudgetPeriod.Monthly -> LocalDate.of(now.year, now.month, 1)
        }
        return start.format(isoFormatter)
    }

    /** Deposits below this amount earn no XP (prevents deposit/withdraw XP farming). */
    const val MIN_XP_DEPOSIT = 10.0

    fun calcXPForAmount(amount: Double): Int =
        if (amount < MIN_XP_DEPOSIT) 0 else max(5, floor(amount / 10.0).toInt())

    /** Real length of the current period: 7, 28-31, or 365-366 days. */
    fun periodLengthDays(period: BudgetPeriod, now: LocalDate = LocalDate.now()): Int {
        return when (period) {
            BudgetPeriod.Weekly -> 7
            BudgetPeriod.Monthly -> now.lengthOfMonth()
            BudgetPeriod.Yearly -> now.lengthOfYear()
        }
    }

    fun xpAtLevelStart(level: Int): Int {
        var sum = 0
        for (i in 1 until level) {
            sum += 100 * i
        }
        return sum
    }

    fun xpForNextLevel(level: Int): Int = 100 * level

    fun getCurrentLevelXP(totalXP: Int, level: Int): Int = totalXP - xpAtLevelStart(level)

    fun getRankTitle(level: Int): String {
        val idx = min(max(1, level), TITLES.lastIndex)
        return TITLES.getOrElse(idx) { TITLES[1] }
    }

    fun computeLevelFromXP(totalXP: Int): Int {
        val safeXP = max(0, totalXP)
        var lvl = 1
        while (safeXP - xpAtLevelStart(lvl) >= xpForNextLevel(lvl)) {
            lvl++
        }
        return lvl
    }

    fun getProratedBudget(
        budget: Double,
        period: BudgetPeriod,
        now: LocalDate = LocalDate.now()
    ): Double {
        if (budget <= 0.0) return 0.0
        val elapsed = max(1, daysElapsed(period, now))
        val length = periodLengthDays(period, now)
        return (budget / length.toDouble()) * min(elapsed, length).toDouble()
    }

    fun getDailyAllowance(
        budget: Double,
        spent: Double,
        period: BudgetPeriod,
        now: LocalDate = LocalDate.now()
    ): Double {
        // Days left including today, so the last day of the period still gets an allowance.
        val daysLeft = periodLengthDays(period, now) - daysElapsed(period, now) + 1
        if (daysLeft <= 0) return 0.0
        val remaining = budget - spent
        return max(remaining / daysLeft.toDouble(), 0.0)
    }

    fun createExpense(
        description: String,
        amount: Double,
        category: ExpenseCategory,
        needWant: NeedWant,
        date: String = todayISO()
    ): Expense = Expense(
        id = UUID.randomUUID().toString(),
        description = description,
        amount = amount,
        category = category,
        date = date,
        needWant = needWant
    )

    fun getPeriodExpenses(
        expenses: List<Expense>,
        period: BudgetPeriod,
        now: LocalDate = LocalDate.now()
    ): List<Expense> {
        val start = getPeriodStartISO(period, now)
        return expenses.filter { it.date >= start }
    }

    fun getDailySpendingLast30Days(
        expenses: List<Expense>,
        now: LocalDate = LocalDate.now()
    ): List<DailySpendingPoint> {
        val totalsByDate = HashMap<String, Double>()
        for (expense in expenses) {
            totalsByDate[expense.date] = (totalsByDate[expense.date] ?: 0.0) + expense.amount
        }

        val points = ArrayList<DailySpendingPoint>(30)
        for (offset in 29 downTo 0) {
            val day = now.minusDays(offset.toLong())
            val iso = day.format(isoFormatter)
            val label = day.format(shortDateFormatter)
            val rawTotal = totalsByDate[iso] ?: 0.0
            val rounded = round(rawTotal * 100.0) / 100.0
            points.add(DailySpendingPoint(date = iso, label = label, total = rounded))
        }
        return points
    }

    data class DepositResult(
        val nextState: AppState,
        val xpEarned: Int,
        val leveledUp: Boolean,
        val newLevel: Int
    )

    fun applyDepositSavings(state: AppState, amount: Double): DepositResult {
        val xpEarned = calcXPForAmount(amount)
        val updatedXP = state.totalXP + xpEarned
        val updatedLevel = computeLevelFromXP(updatedXP)
        return DepositResult(
            nextState = state.copy(
                currentSavings = state.currentSavings + amount,
                totalXP = updatedXP,
                level = updatedLevel
            ),
            xpEarned = xpEarned,
            leveledUp = updatedLevel > state.level,
            newLevel = updatedLevel
        )
    }

    data class WithdrawResult(
        val nextState: AppState,
        val leveledDown: Boolean,
        val newLevel: Int
    )

    fun applyWithdrawSavings(state: AppState, amount: Double): WithdrawResult {
        val actual = min(amount, state.currentSavings)
        val penalty = max(1, floor(actual).toInt())
        val nextXP = max(0, state.totalXP - penalty)
        val nextLevel = computeLevelFromXP(nextXP)
        return WithdrawResult(
            nextState = state.copy(
                currentSavings = state.currentSavings - actual,
                totalXP = nextXP,
                level = nextLevel
            ),
            leveledDown = nextLevel < state.level,
            newLevel = nextLevel
        )
    }

    fun applyClaimSavingsGoal(state: AppState, goalId: String): AppState {
        val targetGoal = state.savingsGoals.firstOrNull { it.id == goalId } ?: return state
        if (targetGoal.achieved || state.currentSavings < targetGoal.targetAmount) {
            return state
        }
        return state.copy(
            currentSavings = state.currentSavings - targetGoal.targetAmount,
            savingsGoals = state.savingsGoals.map { goal ->
                if (goal.id == goalId) goal.copy(achieved = true) else goal
            }
        )
    }

    fun formatPeso(amount: Double): String = String.format(Locale.US, "₱%.2f", amount)
}
