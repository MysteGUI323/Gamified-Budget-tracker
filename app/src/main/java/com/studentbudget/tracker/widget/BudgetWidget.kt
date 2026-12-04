package com.studentbudget.tracker.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.studentbudget.tracker.MainActivity
import com.studentbudget.tracker.R
import com.studentbudget.tracker.data.local.BudgetDatabase
import com.studentbudget.tracker.data.local.BudgetPreferences
import com.studentbudget.tracker.data.repository.BudgetRepository
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.domain.Gamification
import com.studentbudget.tracker.ui.components.XpProgress
import com.studentbudget.tracker.ui.components.rankEmoji
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** What the widget shows, worked out from the saved app data. */
private data class WidgetData(
    val safeToSpend: String,
    val percentUsed: Int,
    val level: Int,
    val rankTitle: String,
    val rankEmoji: String,
    val xpFraction: Float,
    val xpLabel: String,
    val streak: Int,
    val loggedToday: Boolean
)

private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFFB9B6E3)
private val Gold = Color(0xFFFFC53D)
private val Green = Color(0xFF4BE3A0)
private val Amber = Color(0xFFFFB547)
private val Red = Color(0xFFFF6B7A)
private val Track = Color(0x33FFFFFF)

/** Emoji, message and color for how today's spending is going. */
private data class Mood(val emoji: String, val message: String, val color: Color)

private fun moodFor(data: WidgetData): Mood = when {
    data.percentUsed >= 100 -> Mood("🚨", "Over budget, ease up!", Red)
    data.percentUsed >= 80 -> Mood("😬", "Getting tight today", Amber)
    data.streak > 0 && !data.loggedToday -> Mood("😎", "Log today to keep your streak", Green)
    else -> Mood("😎", "You're on track. Nice!", Green)
}

class BudgetWidget : GlanceAppWidget() {

    // Lets the layout adapt to the widget's actual size.
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadData(context)
        provideContent {
            WidgetContent(data)
        }
    }

    private suspend fun loadData(context: Context): WidgetData {
        val repository = BudgetRepository(
            BudgetDatabase.getInstance(context).budgetDao(),
            BudgetPreferences(context)
        )
        val state = repository.appStateFlow.first()
        val spent = BudgetLogic.getPeriodExpenses(state.expenses, state.budgetPeriod).sumOf { it.amount }
        val prorated = BudgetLogic.getProratedBudget(state.monthlyBudget, state.budgetPeriod)
        val allowance = BudgetLogic.getDailyAllowance(state.monthlyBudget, spent, state.budgetPeriod)
        val xp = XpProgress.from(state.totalXP, state.level)
        return WidgetData(
            safeToSpend = BudgetLogic.formatPeso(allowance),
            percentUsed = if (prorated > 0.0) ((spent / prorated) * 100.0).toInt() else 0,
            level = state.level,
            rankTitle = xp.title,
            rankEmoji = rankEmoji(state.level),
            xpFraction = xp.fraction,
            xpLabel = if (xp.isMaxRank) "MAX" else "${xp.currentLevelXP}/${xp.neededXP} XP",
            streak = Gamification.loggingStreak(state.expenses, noSpendDays = state.noSpendDays),
            loggedToday = Gamification.loggedOn(state.expenses, LocalDate.now(), state.noSpendDays)
        )
    }

    companion object {
        /** Refreshes every placed widget; safe to call often. */
        suspend fun refresh(context: Context) {
            runCatching { BudgetWidget().updateAll(context) }
        }
    }
}

@Composable
private fun WidgetContent(data: WidgetData) {
    val compact = LocalSize.current.height < 120.dp
    val mood = moodFor(data)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg))
            .cornerRadius(26.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        // Rank badge, level, title and streak pill
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .size(34.dp)
                    .background(ImageProvider(R.drawable.widget_badge_bg)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = data.rankEmoji, style = TextStyle(fontSize = 17.sp))
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "LV ${data.level}",
                    style = TextStyle(color = ColorProvider(Gold), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = data.rankTitle,
                    style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(R.drawable.widget_pill_bg))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (data.streak > 0) "🔥 ${data.streak}" else "🧊 0",
                    style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        // Today's amount with a mood emoji
        Text(
            text = "SAFE TO SPEND TODAY",
            style = TextStyle(color = ColorProvider(TextSecondary), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = data.safeToSpend,
                style = TextStyle(color = ColorProvider(mood.color), fontSize = 28.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(text = mood.emoji, style = TextStyle(fontSize = 22.sp))
        }

        if (!compact) {
            Text(
                text = mood.message,
                style = TextStyle(color = ColorProvider(TextSecondary), fontSize = 11.sp),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.defaultWeight())

            // XP bar
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = data.xpFraction,
                    modifier = GlanceModifier.defaultWeight().height(6.dp),
                    color = ColorProvider(Gold),
                    backgroundColor = ColorProvider(Track)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = data.xpLabel,
                    style = TextStyle(color = ColorProvider(Gold), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

class BudgetWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BudgetWidget()
}
