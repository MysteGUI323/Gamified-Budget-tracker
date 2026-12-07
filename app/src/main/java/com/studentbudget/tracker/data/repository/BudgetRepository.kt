package com.studentbudget.tracker.data.repository

import com.studentbudget.tracker.data.local.BudgetDao
import com.studentbudget.tracker.data.local.BudgetPreferences
import com.studentbudget.tracker.data.local.ChatMessageEntity
import com.studentbudget.tracker.data.local.ExpenseEntity
import com.studentbudget.tracker.data.local.SavingsGoalEntity
import com.studentbudget.tracker.domain.Achievement
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.domain.GoTymeSync
import com.studentbudget.tracker.domain.GoTymeSyncRecord
import com.studentbudget.tracker.domain.GoTymeTransfer
import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.BudgetPeriod
import com.studentbudget.tracker.model.ChatMessage
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.model.SavingsGoal
import com.studentbudget.tracker.model.ThemeName
import com.studentbudget.tracker.model.TrackingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.UUID

class BudgetRepository(
    private val dao: BudgetDao,
    private val prefs: BudgetPreferences
) {
    private val json = Json { ignoreUnknownKeys = true }

    val appStateFlow: Flow<AppState> = combine(
        prefs.prefsFlow,
        dao.observeExpenses(),
        dao.observeSavingsGoals()
    ) { snapshot, expenseEntities, goalEntities ->
        AppState(
            budgetPeriod = snapshot.budgetPeriod,
            monthlyBudget = snapshot.monthlyBudget,
            needsPercent = snapshot.needsPercent,
            trackingMode = snapshot.trackingMode,
            expenses = expenseEntities.map { it.toDomain() },
            savingsGoal = snapshot.savingsGoal,
            currentSavings = snapshot.currentSavings,
            savingsGoals = goalEntities.map { it.toDomain() },
            totalXP = snapshot.totalXP,
            level = snapshot.level,
            theme = snapshot.theme,
            unlockedAchievements = snapshot.unlockedAchievements,
            noSpendDays = snapshot.noSpendDays,
            reminderEnabled = snapshot.reminderEnabled,
            reminderHour = snapshot.reminderHour,
            reminderMinute = snapshot.reminderMinute,
            goTymeSyncEnabled = snapshot.goTymeSyncEnabled,
            goTymeLog = snapshot.goTymeLog,
            goTymeIssue = snapshot.goTymeIssue
        )
    }

    val chatMessagesFlow: Flow<List<ChatMessage>> = dao.observeChatMessages().map { list ->
        list.map { it.toDomain(json) }
    }

    suspend fun addExpense(
        description: String,
        amount: Double,
        category: ExpenseCategory,
        needWant: NeedWant,
        date: String = BudgetLogic.todayISO()
    ) {
        val expense = BudgetLogic.createExpense(description, amount, category, needWant, date)
        dao.upsertExpense(ExpenseEntity.fromDomain(expense, System.currentTimeMillis()))
        clearNoSpendDay(date)
    }

    suspend fun updateExpense(
        existing: Expense,
        description: String,
        amount: Double,
        category: ExpenseCategory,
        needWant: NeedWant,
        date: String = existing.date
    ) {
        dao.updateExpenseFields(
            id = existing.id,
            description = description,
            amount = amount,
            category = category.displayName,
            needWant = needWant.label,
            date = date
        )
        clearNoSpendDay(date)
    }

    /** Marks or unmarks [date] as a day with no spending. */
    suspend fun setNoSpendDay(date: String, noSpend: Boolean) {
        prefs.update {
            it.copy(noSpendDays = if (noSpend) it.noSpendDays + date else it.noSpendDays - date)
        }
    }

    /** A day with an expense is no longer a no-spend day. */
    private suspend fun clearNoSpendDay(date: String) {
        prefs.update { cur ->
            if (date in cur.noSpendDays) cur.copy(noSpendDays = cur.noSpendDays - date) else cur
        }
    }

    /** Deletes an expense and returns the stored row so it can be restored. */
    suspend fun removeExpense(id: String): ExpenseEntity? {
        val stored = dao.getExpenseById(id)
        dao.deleteExpenseById(id)
        return stored
    }

    /** Puts a deleted expense back in its original position. */
    suspend fun restoreExpense(stored: ExpenseEntity) {
        dao.upsertExpense(stored)
    }

    suspend fun clearExpenses() {
        dao.deleteAllExpenses()
    }

    suspend fun setBudgetConfig(
        amount: Double,
        period: BudgetPeriod,
        needsPercent: Double? = null
    ) {
        prefs.update { cur ->
            cur.copy(
                monthlyBudget = amount,
                budgetPeriod = period,
                needsPercent = needsPercent?.coerceIn(0.0, 100.0) ?: cur.needsPercent
            )
        }
    }

    suspend fun setTrackingMode(mode: TrackingMode) {
        prefs.update { it.copy(trackingMode = mode) }
    }

    suspend fun setSavingsGoal(goal: Double) {
        prefs.update { it.copy(savingsGoal = goal) }
    }

    suspend fun depositSavings(state: AppState, amount: Double): BudgetLogic.DepositResult {
        val result = BudgetLogic.applyDepositSavings(state, amount)
        prefs.update { cur ->
            cur.copy(
                currentSavings = result.nextState.currentSavings,
                totalXP = result.nextState.totalXP,
                level = result.nextState.level
            )
        }
        return result
    }

    suspend fun withdrawSavings(state: AppState, amount: Double): BudgetLogic.WithdrawResult {
        val result = BudgetLogic.applyWithdrawSavings(state, amount)
        prefs.update { cur ->
            cur.copy(
                currentSavings = result.nextState.currentSavings,
                totalXP = result.nextState.totalXP,
                level = result.nextState.level
            )
        }
        return result
    }

    suspend fun addSavingsGoal(name: String, targetAmount: Double) {
        val goal = SavingsGoal(
            id = UUID.randomUUID().toString(),
            name = name,
            targetAmount = targetAmount,
            achieved = false
        )
        dao.upsertSavingsGoal(SavingsGoalEntity.fromDomain(goal, System.currentTimeMillis()))
    }

    suspend fun removeSavingsGoal(id: String) {
        dao.deleteSavingsGoalById(id)
    }

    suspend fun claimSavingsGoal(state: AppState, id: String) {
        val target = state.savingsGoals.firstOrNull { it.id == id } ?: return
        if (target.achieved || state.currentSavings < target.targetAmount) return
        val nextSavings = state.currentSavings - target.targetAmount
        prefs.update { it.copy(currentSavings = nextSavings) }
        dao.upsertSavingsGoal(
            SavingsGoalEntity.fromDomain(
                target.copy(achieved = true),
                System.currentTimeMillis()
            )
        )
    }

    data class AchievementUnlock(
        val unlocked: List<Achievement>,
        val leveledUp: Boolean,
        val newLevel: Int
    )

    /**
     * Marks [earned] achievements as unlocked and adds their XP, once each.
     * Runs as one DataStore edit, so an achievement can never pay out twice.
     */
    suspend fun unlockAchievements(earned: List<Achievement>): AchievementUnlock {
        var added: List<Achievement> = emptyList()
        var oldLevel = 1
        var newLevel = 1
        prefs.update { cur ->
            added = earned.filter { it.id !in cur.unlockedAchievements }
            oldLevel = cur.level
            newLevel = cur.level
            if (added.isEmpty()) {
                cur
            } else {
                val xp = cur.totalXP + added.sumOf { it.xpReward }
                newLevel = BudgetLogic.computeLevelFromXP(xp)
                cur.copy(
                    unlockedAchievements = cur.unlockedAchievements + added.map { it.id },
                    totalXP = xp,
                    level = newLevel
                )
            }
        }
        return AchievementUnlock(added, newLevel > oldLevel, newLevel)
    }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        prefs.update { it.copy(reminderEnabled = enabled, reminderHour = hour, reminderMinute = minute) }
    }

    suspend fun hasExpenseOn(date: String): Boolean = dao.countExpensesOnDate(date) > 0

    /** True if [date] has an expense or is marked as a no-spend day. */
    suspend fun isDayLogged(date: String, noSpendDays: Set<String>): Boolean =
        date in noSpendDays || hasExpenseOn(date)

    // GoTyme sync

    data class GoTymeSyncSettings(val enabled: Boolean, val enabledAtMs: Long)

    suspend fun goTymeSyncSettings(): GoTymeSyncSettings {
        val snapshot = prefs.prefsFlow.first()
        return GoTymeSyncSettings(snapshot.goTymeSyncEnabled, snapshot.goTymeEnabledAtMs)
    }

    suspend fun setGoTymeSync(enabled: Boolean) {
        prefs.update { cur ->
            cur.copy(
                goTymeSyncEnabled = enabled,
                // Start the clock when sync is switched on, so older notifications are skipped.
                goTymeEnabledAtMs = if (enabled && !cur.goTymeSyncEnabled) System.currentTimeMillis() else cur.goTymeEnabledAtMs,
                goTymeIssue = if (enabled) "" else cur.goTymeIssue
            )
        }
    }

    /**
     * Adds a GoTyme transfer to savings (with XP) in one atomic edit.
     * Returns the record, or null if this transfer was already synced.
     */
    suspend fun applyGoTymeTransfer(transfer: GoTymeTransfer): GoTymeSyncRecord? {
        var applied: GoTymeSyncRecord? = null
        prefs.update { cur ->
            val result = GoTymeSync.apply(
                GoTymeSync.Totals(cur.currentSavings, cur.totalXP, cur.goTymeLog),
                transfer,
                System.currentTimeMillis()
            )
            if (result == null) {
                cur
            } else {
                val (totals, record) = result
                applied = record
                cur.copy(
                    currentSavings = totals.savings,
                    totalXP = totals.totalXP,
                    level = BudgetLogic.computeLevelFromXP(totals.totalXP),
                    goTymeLog = totals.log
                )
            }
        }
        return applied
    }

    /** Reverses a synced GoTyme transfer. Returns false if it was already undone. */
    suspend fun undoGoTymeTransfer(id: String): Boolean {
        var undone = false
        prefs.update { cur ->
            val totals = GoTymeSync.undo(
                GoTymeSync.Totals(cur.currentSavings, cur.totalXP, cur.goTymeLog),
                id
            )
            if (totals == null) {
                cur
            } else {
                undone = true
                cur.copy(
                    currentSavings = totals.savings,
                    totalXP = totals.totalXP,
                    level = BudgetLogic.computeLevelFromXP(totals.totalXP),
                    goTymeLog = totals.log
                )
            }
        }
        return undone
    }

    suspend fun setGoTymeIssue(issue: String) {
        prefs.update { it.copy(goTymeIssue = issue) }
    }

    suspend fun setTheme(theme: ThemeName) {
        prefs.update { it.copy(theme = theme) }
    }

    suspend fun importState(restored: AppState) {
        val baseTime = System.currentTimeMillis()
        val expenseEntities = restored.expenses.mapIndexed { idx, expense ->
            ExpenseEntity.fromDomain(expense, baseTime + idx)
        }
        val goalEntities = restored.savingsGoals.mapIndexed { idx, goal ->
            SavingsGoalEntity.fromDomain(goal, baseTime + idx)
        }
        dao.replaceAllExpensesAndGoals(expenseEntities, goalEntities)
        prefs.update {
            it.copy(
                budgetPeriod = restored.budgetPeriod,
                monthlyBudget = restored.monthlyBudget,
                needsPercent = restored.needsPercent,
                trackingMode = restored.trackingMode,
                savingsGoal = restored.savingsGoal,
                currentSavings = restored.currentSavings,
                totalXP = restored.totalXP,
                level = restored.level,
                theme = restored.theme
            )
        }
    }

    suspend fun resetSavings() {
        dao.deleteAllSavingsGoals()
        prefs.update {
            it.copy(
                currentSavings = 0.0,
                savingsGoal = 1000.0
            )
        }
    }

    suspend fun resetXP() {
        prefs.update {
            it.copy(
                totalXP = 0,
                level = 1
            )
        }
    }

    suspend fun resetSavingsAndXP() {
        dao.deleteAllSavingsGoals()
        prefs.update {
            it.copy(
                currentSavings = 0.0,
                savingsGoal = 1000.0,
                totalXP = 0,
                level = 1
            )
        }
    }

    suspend fun fullReset() {
        dao.replaceAllExpensesAndGoals(emptyList(), emptyList())
        prefs.update { cur ->
            cur.copy(
                budgetPeriod = BudgetPeriod.Monthly,
                monthlyBudget = 5000.0,
                needsPercent = 50.0,
                trackingMode = TrackingMode.Basic,
                savingsGoal = 1000.0,
                currentSavings = 0.0,
                totalXP = 0,
                level = 1,
                theme = cur.theme,
                unlockedAchievements = emptySet(),
                noSpendDays = emptySet(),
                goTymeLog = emptyList(),
                goTymeIssue = ""
            )
        }
    }

    suspend fun upsertChatMessage(message: ChatMessage) {
        dao.upsertChatMessage(ChatMessageEntity.fromDomain(message, json))
        dao.trimChatHistory()
    }

    suspend fun deleteChatMessage(id: String) {
        dao.deleteChatMessageById(id)
    }

    suspend fun clearChatHistory() {
        dao.deleteAllChatMessages()
    }
}
