package com.studentbudget.tracker.model

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

enum class ExpenseCategory(
    val displayName: String,
    val emoji: String,
    val color: Color
) {
    Food("Food", "🍜", Color(255, 149, 0)),
    Transport("Transport", "🚌", Color(0, 122, 255)),
    School("School", "📚", Color(52, 199, 89)),
    Entertainment("Entertainment", "🎮", Color(175, 82, 222)),
    Health("Health", "💊", Color(255, 59, 48)),
    Shopping("Shopping", "🛍️", Color(255, 204, 0)),
    Other("Other", "📁", Color(130, 130, 152));

    companion object {
        fun fromStringOrOther(raw: String): ExpenseCategory =
            entries.firstOrNull { it.displayName.equals(raw.trim(), ignoreCase = true) } ?: Other
    }
}

enum class NeedWant(val label: String) {
    Need("Need"),
    Want("Want");

    companion object {
        fun fromStringOrNeed(raw: String): NeedWant =
            if (raw.trim().equals("Want", ignoreCase = true)) Want else Need
    }
}

enum class BudgetPeriod(val label: String, val days: Int) {
    Weekly("Weekly", 7),
    Monthly("Monthly", 30),
    Yearly("Yearly", 365);

    companion object {
        fun fromStringOrMonthly(raw: String): BudgetPeriod =
            entries.firstOrNull { it.label.equals(raw.trim(), ignoreCase = true) } ?: Monthly
    }
}

enum class TrackingMode(val label: String) {
    Basic("Basic"),
    Advanced("Advanced");

    companion object {
        fun fromStringOrBasic(raw: String): TrackingMode =
            if (raw.trim().equals("Advanced", ignoreCase = true)) Advanced else Basic
    }
}

enum class ThemeName(val displayName: String) {
    Dark("Dark"),
    DarkAmoled("Dark AMOLED"),
    Light("Light"),
    MidnightBlue("Midnight Blue"),
    ForestGreen("Forest Green"),
    WarmSunset("Warm Sunset");

    companion object {
        fun fromStringOrDark(raw: String): ThemeName =
            entries.firstOrNull { it.displayName.equals(raw.trim(), ignoreCase = true) } ?: Dark
    }
}

@Serializable
data class GroundingSource(
    val title: String,
    val uri: String
)

enum class ChatRole {
    USER,
    ASSISTANT
}

data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val text: String,
    val timestampEpochMs: Long,
    val sources: List<GroundingSource> = emptyList(),
    val modelUsed: String? = null,
    val searchUsed: Boolean = false
)

data class Expense(
    val id: String,
    val description: String,
    val amount: Double,
    val category: ExpenseCategory,
    val date: String, // YYYY-MM-DD
    val needWant: NeedWant
)

data class SavingsGoal(
    val id: String,
    val name: String,
    val targetAmount: Double,
    val achieved: Boolean
)

data class AppState(
    val budgetPeriod: BudgetPeriod = BudgetPeriod.Monthly,
    val monthlyBudget: Double = 5000.0,
    val needsPercent: Double = 50.0,
    val trackingMode: TrackingMode = TrackingMode.Basic,
    val expenses: List<Expense> = emptyList(),
    val savingsGoal: Double = 1000.0,
    val currentSavings: Double = 0.0,
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val totalXP: Int = 0,
    val level: Int = 1,
    val theme: ThemeName = ThemeName.Dark
)

data class DailySpendingPoint(
    val date: String,
    val label: String,
    val total: Double
)

data class QuickTipsResult(
    val summary: String,
    val tips: List<String>,
    val model: String? = null
)

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Expenses : AppRoute

    @Serializable
    data object Budget : AppRoute

    @Serializable
    data object Savings : AppRoute

    @Serializable
    data object History : AppRoute

    @Serializable
    data object Advisor : AppRoute

    @Serializable
    data object Settings : AppRoute
}
