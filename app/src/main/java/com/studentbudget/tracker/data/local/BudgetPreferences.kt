package com.studentbudget.tracker.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.studentbudget.tracker.domain.GoTymeSyncRecord
import com.studentbudget.tracker.model.BudgetPeriod
import com.studentbudget.tracker.model.ThemeName
import com.studentbudget.tracker.model.TrackingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.budgetDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "student_budget_prefs"
)

data class BudgetPrefsSnapshot(
    val budgetPeriod: BudgetPeriod = BudgetPeriod.Monthly,
    val monthlyBudget: Double = 5000.0,
    val needsPercent: Double = 50.0,
    val trackingMode: TrackingMode = TrackingMode.Basic,
    val savingsGoal: Double = 1000.0,
    val currentSavings: Double = 0.0,
    val totalXP: Int = 0,
    val level: Int = 1,
    val theme: ThemeName = ThemeName.Dark,
    val unlockedAchievements: Set<String> = emptySet(),
    val noSpendDays: Set<String> = emptySet(),
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val goTymeSyncEnabled: Boolean = false,
    /** Notifications posted before sync was turned on are ignored. */
    val goTymeEnabledAtMs: Long = 0L,
    val goTymeLog: List<GoTymeSyncRecord> = emptyList(),
    val goTymeIssue: String = ""
)

class BudgetPreferences(private val context: Context) {
    private object Keys {
        val BUDGET_PERIOD = stringPreferencesKey("budget_period")
        val MONTHLY_BUDGET = doublePreferencesKey("monthly_budget")
        val NEEDS_PERCENT = doublePreferencesKey("needs_percent")
        val TRACKING_MODE = stringPreferencesKey("tracking_mode")
        val SAVINGS_GOAL = doublePreferencesKey("savings_goal")
        val CURRENT_SAVINGS = doublePreferencesKey("current_savings")
        val TOTAL_XP = intPreferencesKey("total_xp")
        val LEVEL = intPreferencesKey("level")
        val THEME = stringPreferencesKey("theme")
        val UNLOCKED_ACHIEVEMENTS = stringSetPreferencesKey("unlocked_achievements")
        val NO_SPEND_DAYS = stringSetPreferencesKey("no_spend_days")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val GOTYME_SYNC_ENABLED = booleanPreferencesKey("gotyme_sync_enabled")
        val GOTYME_ENABLED_AT = longPreferencesKey("gotyme_enabled_at")
        val GOTYME_LOG = stringPreferencesKey("gotyme_log")
        val GOTYME_ISSUE = stringPreferencesKey("gotyme_issue")
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun decodeLog(raw: String?): List<GoTymeSyncRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<GoTymeSyncRecord>>(raw) }.getOrDefault(emptyList())
    }

    private fun readSnapshot(prefs: Preferences): BudgetPrefsSnapshot = BudgetPrefsSnapshot(
        budgetPeriod = BudgetPeriod.fromStringOrMonthly(
            prefs[Keys.BUDGET_PERIOD] ?: BudgetPeriod.Monthly.label
        ),
        monthlyBudget = prefs[Keys.MONTHLY_BUDGET] ?: 5000.0,
        needsPercent = (prefs[Keys.NEEDS_PERCENT] ?: 50.0).coerceIn(0.0, 100.0),
        trackingMode = TrackingMode.fromStringOrBasic(
            prefs[Keys.TRACKING_MODE] ?: TrackingMode.Basic.label
        ),
        savingsGoal = prefs[Keys.SAVINGS_GOAL] ?: 1000.0,
        currentSavings = prefs[Keys.CURRENT_SAVINGS] ?: 0.0,
        totalXP = (prefs[Keys.TOTAL_XP] ?: 0).coerceAtLeast(0),
        level = (prefs[Keys.LEVEL] ?: 1).coerceAtLeast(1),
        theme = ThemeName.fromStringOrDark(
            prefs[Keys.THEME] ?: ThemeName.Dark.displayName
        ),
        unlockedAchievements = prefs[Keys.UNLOCKED_ACHIEVEMENTS] ?: emptySet(),
        noSpendDays = prefs[Keys.NO_SPEND_DAYS] ?: emptySet(),
        reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
        reminderHour = (prefs[Keys.REMINDER_HOUR] ?: 20).coerceIn(0, 23),
        reminderMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
        goTymeSyncEnabled = prefs[Keys.GOTYME_SYNC_ENABLED] ?: false,
        goTymeEnabledAtMs = prefs[Keys.GOTYME_ENABLED_AT] ?: 0L,
        goTymeLog = decodeLog(prefs[Keys.GOTYME_LOG]),
        goTymeIssue = prefs[Keys.GOTYME_ISSUE] ?: ""
    )

    val prefsFlow: Flow<BudgetPrefsSnapshot> = context.budgetDataStore.data.map { prefs ->
        readSnapshot(prefs)
    }

    suspend fun update(transform: (BudgetPrefsSnapshot) -> BudgetPrefsSnapshot) {
        context.budgetDataStore.edit { prefs ->
            val current = readSnapshot(prefs)
            val next = transform(current)
            prefs[Keys.BUDGET_PERIOD] = next.budgetPeriod.label
            prefs[Keys.MONTHLY_BUDGET] = next.monthlyBudget
            prefs[Keys.NEEDS_PERCENT] = next.needsPercent.coerceIn(0.0, 100.0)
            prefs[Keys.TRACKING_MODE] = next.trackingMode.label
            prefs[Keys.SAVINGS_GOAL] = next.savingsGoal
            prefs[Keys.CURRENT_SAVINGS] = next.currentSavings
            prefs[Keys.TOTAL_XP] = next.totalXP.coerceAtLeast(0)
            prefs[Keys.LEVEL] = next.level.coerceAtLeast(1)
            prefs[Keys.THEME] = next.theme.displayName
            prefs[Keys.UNLOCKED_ACHIEVEMENTS] = next.unlockedAchievements
            prefs[Keys.NO_SPEND_DAYS] = next.noSpendDays
            prefs[Keys.REMINDER_ENABLED] = next.reminderEnabled
            prefs[Keys.REMINDER_HOUR] = next.reminderHour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = next.reminderMinute.coerceIn(0, 59)
            prefs[Keys.GOTYME_SYNC_ENABLED] = next.goTymeSyncEnabled
            prefs[Keys.GOTYME_ENABLED_AT] = next.goTymeEnabledAtMs
            prefs[Keys.GOTYME_LOG] = json.encodeToString(next.goTymeLog)
            prefs[Keys.GOTYME_ISSUE] = next.goTymeIssue
        }
    }
}
