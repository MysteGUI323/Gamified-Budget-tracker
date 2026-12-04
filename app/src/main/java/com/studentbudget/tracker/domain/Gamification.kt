package com.studentbudget.tracker.domain

import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.Expense
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Facts about the player that achievements are checked against. */
data class PlayerStats(
    val expenseCount: Int,
    val streak: Int,
    val underBudgetLastWeek: Boolean,
    val currentSavings: Double,
    val goalsClaimed: Int,
    val level: Int,
    val noSpendDays: Int = 0
)

data class Achievement(
    val id: String,
    val emoji: String,
    val title: String,
    val description: String,
    val xpReward: Int,
    val isEarned: (PlayerStats) -> Boolean
)

object Gamification {
    /** Days needed with at least one expense for the weekly budget achievement. */
    const val UNDER_BUDGET_MIN_LOGGED_DAYS = 4

    val ACHIEVEMENTS: List<Achievement> = listOf(
        Achievement("first_expense", "🧾", "First Steps", "Log your first expense.", 10) { it.expenseCount >= 1 },
        Achievement("expenses_25", "📒", "Bookkeeper", "Log 25 expenses.", 30) { it.expenseCount >= 25 },
        Achievement("expenses_100", "📚", "Ledger Legend", "Log 100 expenses.", 100) { it.expenseCount >= 100 },
        Achievement("streak_3", "🔥", "Warming Up", "Log expenses 3 days in a row.", 15) { it.streak >= 3 },
        Achievement("streak_7", "🔥", "On Fire", "Log expenses 7 days in a row.", 50) { it.streak >= 7 },
        Achievement("streak_30", "☄️", "Unstoppable", "Log expenses 30 days in a row.", 200) { it.streak >= 30 },
        Achievement(
            "under_budget_week", "🛡️", "Week Warrior",
            "Stay under budget for the last 7 days (logging on at least $UNDER_BUDGET_MIN_LOGGED_DAYS of them).", 60
        ) { it.underBudgetLastWeek },
        Achievement("saved_1000", "💰", "First ₱1,000", "Have ₱1,000 in savings.", 50) { it.currentSavings >= 1000.0 },
        Achievement("saved_10000", "🏦", "Big Saver", "Have ₱10,000 in savings.", 150) { it.currentSavings >= 10000.0 },
        Achievement("goal_claimed", "🎁", "Goal Getter", "Claim a savings goal.", 40) { it.goalsClaimed >= 1 },
        Achievement("no_spend_3", "🧘", "Zero Hero", "Have 3 no-spend days.", 30) { it.noSpendDays >= 3 },
        Achievement("level_5", "⭐", "Halfway Hero", "Reach level 5.", 25) { it.level >= 5 }
    )

    fun achievementById(id: String): Achievement? = ACHIEVEMENTS.firstOrNull { it.id == id }

    /** True if [day] has an expense or was marked as a no-spend day. */
    fun loggedOn(
        expenses: List<Expense>,
        day: LocalDate,
        noSpendDays: Set<String> = emptySet()
    ): Boolean {
        val iso = day.toString()
        return iso in noSpendDays || expenses.any { it.date == iso }
    }

    /**
     * Consecutive days with at least one expense or a no-spend mark, counting
     * back from today. If nothing is logged today yet, the streak counts from
     * yesterday so it isn't lost until the day is over.
     */
    fun loggingStreak(
        expenses: List<Expense>,
        today: LocalDate = LocalDate.now(),
        noSpendDays: Set<String> = emptySet()
    ): Int {
        val days = expenses.mapTo(HashSet()) { it.date }
        days.addAll(noSpendDays)
        var cursor = if (today.toString() in days) today else today.minusDays(1)
        var streak = 0
        while (cursor.toString() in days) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * True when spending over the 7 days before today stayed within the budget
     * for those days, and enough of them were logged (expenses or no-spend days).
     */
    fun underBudgetLastWeek(state: AppState, today: LocalDate = LocalDate.now()): Boolean {
        if (state.monthlyBudget <= 0.0) return false
        val window = (1L..7L).map { today.minusDays(it) }
        val windowIso = window.mapTo(HashSet()) { it.toString() }
        val inWindow = state.expenses.filter { it.date in windowIso }
        val loggedDays = (inWindow.mapTo(HashSet()) { it.date } + state.noSpendDays.filter { it in windowIso }).size
        if (loggedDays < UNDER_BUDGET_MIN_LOGGED_DAYS) return false
        val allowed = window.sumOf { day ->
            state.monthlyBudget / BudgetLogic.periodLengthDays(state.budgetPeriod, day).toDouble()
        }
        return inWindow.sumOf { it.amount } <= allowed
    }

    fun statsFor(state: AppState, today: LocalDate = LocalDate.now()): PlayerStats = PlayerStats(
        expenseCount = state.expenses.size,
        streak = loggingStreak(state.expenses, today, state.noSpendDays),
        underBudgetLastWeek = underBudgetLastWeek(state, today),
        currentSavings = state.currentSavings,
        goalsClaimed = state.savingsGoals.count { it.achieved },
        level = state.level,
        noSpendDays = state.noSpendDays.size
    )

    /** Achievements earned by [state] that aren't in [alreadyUnlocked] yet. */
    fun newlyEarned(
        state: AppState,
        alreadyUnlocked: Set<String>,
        today: LocalDate = LocalDate.now()
    ): List<Achievement> {
        val stats = statsFor(state, today)
        return ACHIEVEMENTS.filter { it.id !in alreadyUnlocked && it.isEarned(stats) }
    }
}

object ReminderLogic {
    const val DEFAULT_HOUR = 20
    const val DEFAULT_MINUTE = 0

    /** Milliseconds from [now] until the next [hour]:[minute] (today if still ahead, else tomorrow). */
    fun millisUntilNext(hour: Int, minute: Int, now: LocalDateTime = LocalDateTime.now()): Long {
        var next = now.toLocalDate().atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }
}
