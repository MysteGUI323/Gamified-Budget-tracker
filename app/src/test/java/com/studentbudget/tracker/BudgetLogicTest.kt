package com.studentbudget.tracker

import com.studentbudget.tracker.domain.AdvisorLogic
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.domain.Gamification
import com.studentbudget.tracker.domain.GoTymeParseResult
import com.studentbudget.tracker.domain.GoTymeParser
import com.studentbudget.tracker.domain.GoTymeSync
import com.studentbudget.tracker.domain.GoTymeTransfer
import com.studentbudget.tracker.domain.TransferDirection
import com.studentbudget.tracker.domain.ReminderLogic
import com.studentbudget.tracker.domain.MarkdownBlock
import com.studentbudget.tracker.domain.InlineToken
import com.studentbudget.tracker.domain.SaveFileCodec
import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.BudgetPeriod
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.model.SavingsGoal
import com.studentbudget.tracker.model.ThemeName
import com.studentbudget.tracker.model.TrackingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class BudgetLogicTest {
    @Test
    fun proratedBudgetAndDailyAllowanceCalculations() {
        val sampleDate = LocalDate.of(2026, 11, 26) // Thursday -> ISO day 4

        assertEquals(4, BudgetLogic.daysElapsed(BudgetPeriod.Weekly, sampleDate))
        assertEquals(26, BudgetLogic.daysElapsed(BudgetPeriod.Monthly, sampleDate))

        assertEquals(400.0, BudgetLogic.getProratedBudget(700.0, BudgetPeriod.Weekly, sampleDate), 0.01)
        // Thursday: 4 days left including today -> (700 - 250) / 4
        assertEquals(112.5, BudgetLogic.getDailyAllowance(700.0, 250.0, BudgetPeriod.Weekly, sampleDate), 0.01)
        assertEquals(0.0, BudgetLogic.getDailyAllowance(700.0, 900.0, BudgetPeriod.Weekly, sampleDate), 0.01)
        assertEquals(0.0, BudgetLogic.getProratedBudget(0.0, BudgetPeriod.Monthly, sampleDate), 0.01)
    }

    @Test
    fun periodFilteringIncludesOnlyExpensesWithinCurrentPeriod() {
        val sampleDate = LocalDate.of(2026, 11, 26)
        assertEquals("2026-11-23", BudgetLogic.getPeriodStartISO(BudgetPeriod.Weekly, sampleDate))
        assertEquals("2026-11-01", BudgetLogic.getPeriodStartISO(BudgetPeriod.Monthly, sampleDate))
        assertEquals("2026-01-01", BudgetLogic.getPeriodStartISO(BudgetPeriod.Yearly, sampleDate))

        val expenses = listOf(
            BudgetLogic.createExpense("Old lunch", 100.0, ExpenseCategory.Food, NeedWant.Need, "2026-10-31"),
            BudgetLogic.createExpense("Monday bus", 50.0, ExpenseCategory.Transport, NeedWant.Need, "2026-11-23"),
            BudgetLogic.createExpense("Coffee", 120.0, ExpenseCategory.Food, NeedWant.Want, "2026-11-26")
        )

        assertEquals(2, BudgetLogic.getPeriodExpenses(expenses, BudgetPeriod.Monthly, sampleDate).size)
        assertEquals(2, BudgetLogic.getPeriodExpenses(expenses, BudgetPeriod.Weekly, sampleDate).size)
    }

    @Test
    fun xpCalculationLevelUpLevelDownAndRankTitles() {
        assertEquals(5, BudgetLogic.calcXPForAmount(10.0))
        assertEquals(50, BudgetLogic.calcXPForAmount(500.0))
        assertEquals(125, BudgetLogic.calcXPForAmount(1250.0))

        assertEquals(1, BudgetLogic.computeLevelFromXP(0))
        assertEquals(1, BudgetLogic.computeLevelFromXP(99))
        assertEquals(2, BudgetLogic.computeLevelFromXP(100))
        assertEquals(2, BudgetLogic.computeLevelFromXP(299))
        assertEquals(3, BudgetLogic.computeLevelFromXP(300))

        assertEquals(50, BudgetLogic.getCurrentLevelXP(150, 2))
        assertEquals(200, BudgetLogic.xpForNextLevel(2))
        assertEquals("Broke Boy", BudgetLogic.getRankTitle(1))
        assertEquals("Financial Legend", BudgetLogic.getRankTitle(10))
        assertEquals("Financial Legend", BudgetLogic.getRankTitle(99))

        val deposit = BudgetLogic.applyDepositSavings(AppState(), 1000.0)
        assertEquals(100, deposit.xpEarned)
        assertTrue(deposit.leveledUp)
        assertEquals(2, deposit.newLevel)
        assertEquals(1000.0, deposit.nextState.currentSavings, 0.01)

        val withdraw = BudgetLogic.applyWithdrawSavings(deposit.nextState, 20.0)
        assertTrue(withdraw.leveledDown)
        assertEquals(1, withdraw.newLevel)
        assertEquals(980.0, withdraw.nextState.currentSavings, 0.01)
        assertEquals(80, withdraw.nextState.totalXP)
    }

    @Test
    fun goalClaimingTransitions() {
        val state = AppState(
            currentSavings = 600.0,
            savingsGoals = listOf(
                SavingsGoal("g1", "Calculator", 500.0, false),
                SavingsGoal("g2", "Laptop", 2000.0, false)
            )
        )

        val claimed = BudgetLogic.applyClaimSavingsGoal(state, "g1")
        assertEquals(100.0, claimed.currentSavings, 0.01)
        assertTrue(claimed.savingsGoals[0].achieved)

        val cannotClaim = BudgetLogic.applyClaimSavingsGoal(claimed, "g2")
        assertEquals(100.0, cannotClaim.currentSavings, 0.01)
        assertFalse(cannotClaim.savingsGoals[1].achieved)
    }

    @Test
    fun desktopV2AndV3SaveFileCodec() {
        val sample = AppState(
            budgetPeriod = BudgetPeriod.Weekly,
            monthlyBudget = 1500.0,
            needsPercent = 60.0,
            trackingMode = TrackingMode.Advanced,
            savingsGoal = 2500.0,
            currentSavings = 800.0,
            totalXP = 120,
            level = 2,
            theme = ThemeName.Light,
            expenses = listOf(
                BudgetLogic.createExpense("Coffee | Cake", 185.5, ExpenseCategory.Food, NeedWant.Want, "2026-11-25")
            ),
            savingsGoals = listOf(
                SavingsGoal("g1", "Books | Bag", 700.0, false)
            )
        )

        val serialized = SaveFileCodec.serialize(sample)
        val restored = SaveFileCodec.parse(serialized)

        assertEquals(BudgetPeriod.Weekly, restored.budgetPeriod)
        assertEquals(1500.0, restored.monthlyBudget, 0.01)
        assertEquals(60.0, restored.needsPercent, 0.01)
        assertEquals(TrackingMode.Advanced, restored.trackingMode)
        assertEquals(ThemeName.Light, restored.theme)
        assertEquals(1, restored.expenses.size)
        assertEquals("Coffee | Cake", restored.expenses[0].description)
        assertEquals(NeedWant.Want, restored.expenses[0].needWant)
        assertEquals("Books | Bag", restored.savingsGoals[0].name)

        val legacyV2 = "BUDGET=3000\nTHEME=Dark AMOLED\nEXPENSE_0=2026-11-20|School|Notebook|75.0\n"
        val parsedV2 = SaveFileCodec.parse(legacyV2)
        assertEquals(3000.0, parsedV2.monthlyBudget, 0.01)
        assertEquals(ThemeName.DarkAmoled, parsedV2.theme)
        assertEquals(1, parsedV2.expenses.size)
        assertEquals(NeedWant.Need, parsedV2.expenses[0].needWant)
    }

    @Test
    fun dailySpendingLast30Days() {
        val now = LocalDate.of(2026, 11, 26)
        val expenses = listOf(
            BudgetLogic.createExpense("Too old", 999.0, ExpenseCategory.Other, NeedWant.Want, "2026-10-27"),
            BudgetLogic.createExpense("Boundary day", 120.0, ExpenseCategory.Food, NeedWant.Need, "2026-10-28"),
            BudgetLogic.createExpense("Morning coffee", 80.0, ExpenseCategory.Food, NeedWant.Want, "2026-11-26"),
            BudgetLogic.createExpense("Dinner", 220.5, ExpenseCategory.Food, NeedWant.Need, "2026-11-26")
        )

        val series = BudgetLogic.getDailySpendingLast30Days(expenses, now)
        assertEquals(30, series.size)
        assertEquals("2026-10-28", series[0].date)
        assertEquals(120.0, series[0].total, 0.01)
        assertEquals(0.0, series[1].total, 0.01)
        assertEquals("2026-11-26", series[29].date)
        assertEquals(300.5, series[29].total, 0.01)
    }

    @Test
    fun sanitizeSourceUrlAndMarkdownParser() {
        assertEquals("https://example.com/tips", AdvisorLogic.sanitizeSourceUrl("https://example.com/tips"))
        assertEquals("http://bsp.gov.ph/rates", AdvisorLogic.sanitizeSourceUrl("http://bsp.gov.ph/rates"))
        assertNull(AdvisorLogic.sanitizeSourceUrl("javascript:alert(1)"))
        assertNull(AdvisorLogic.sanitizeSourceUrl("data:text/html,hi"))
        assertNull(AdvisorLogic.sanitizeSourceUrl("not-a-url"))

        val md = listOf(
            "## Weekly Plan",
            "Stay under **₱200** per day using `Food` prep.",
            "- Pack lunch [Guide](https://example.com/lunch)",
            "- Skip [Bad](javascript:void(0)) links",
            "1. Save ₱50 every Monday"
        ).joinToString("\n")

        val blocks = AdvisorLogic.parseMarkdownBlocks(md)
        assertEquals(4, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertTrue(blocks[1] is MarkdownBlock.Paragraph)
        assertTrue(blocks[2] is MarkdownBlock.UnorderedList)
        assertTrue(blocks[3] is MarkdownBlock.OrderedList)

        val ul = blocks[2] as MarkdownBlock.UnorderedList
        assertTrue(ul.items[0].any { it is InlineToken.Link && it.href == "https://example.com/lunch" })
        assertFalse(ul.items[1].any { it is InlineToken.Link })
    }

    @Test
    fun smallDepositsEarnNoXpSoDepositWithdrawCannotFarm() {
        assertEquals(0, BudgetLogic.calcXPForAmount(1.0))
        assertEquals(0, BudgetLogic.calcXPForAmount(9.99))
        assertEquals(5, BudgetLogic.calcXPForAmount(10.0))

        var state = AppState()
        repeat(20) {
            state = BudgetLogic.applyDepositSavings(state, 1.0).nextState
            state = BudgetLogic.applyWithdrawSavings(state, 1.0).nextState
        }
        assertEquals(0, state.totalXP)

        var state2 = AppState()
        repeat(20) {
            state2 = BudgetLogic.applyDepositSavings(state2, 10.0).nextState
            state2 = BudgetLogic.applyWithdrawSavings(state2, 10.0).nextState
        }
        assertEquals(0, state2.totalXP)
    }

    @Test
    fun monthlyAndYearlyUseRealPeriodLength() {
        val jan31 = LocalDate.of(2026, 1, 31)
        assertEquals(31, BudgetLogic.periodLengthDays(BudgetPeriod.Monthly, jan31))
        assertEquals(5000.0, BudgetLogic.getProratedBudget(5000.0, BudgetPeriod.Monthly, jan31), 0.01)
        // Last day still has an allowance: everything that is left
        assertEquals(1000.0, BudgetLogic.getDailyAllowance(5000.0, 4000.0, BudgetPeriod.Monthly, jan31), 0.01)

        val feb28 = LocalDate.of(2026, 2, 28)
        assertEquals(28, BudgetLogic.periodLengthDays(BudgetPeriod.Monthly, feb28))
        assertEquals(2800.0, BudgetLogic.getProratedBudget(2800.0, BudgetPeriod.Monthly, feb28), 0.01)
        assertEquals(800.0, BudgetLogic.getDailyAllowance(2800.0, 2000.0, BudgetPeriod.Monthly, feb28), 0.01)

        val feb1 = LocalDate.of(2026, 2, 1)
        assertEquals(100.0, BudgetLogic.getDailyAllowance(2800.0, 0.0, BudgetPeriod.Monthly, feb1), 0.01)

        assertEquals(366, BudgetLogic.periodLengthDays(BudgetPeriod.Yearly, LocalDate.of(2028, 6, 1)))
        assertEquals(365, BudgetLogic.periodLengthDays(BudgetPeriod.Yearly, LocalDate.of(2026, 6, 1)))
    }

    @Test
    fun advisorDailyAllowanceMatchesHomeScreen() {
        val now = LocalDate.of(2026, 11, 10) // 30-day month, day 10 -> 21 days left incl. today
        val state = AppState(
            monthlyBudget = 3000.0,
            budgetPeriod = BudgetPeriod.Monthly,
            expenses = listOf(
                BudgetLogic.createExpense("Lunch", 900.0, ExpenseCategory.Food, NeedWant.Need, "2026-11-05")
            )
        )
        val expected = BudgetLogic.getDailyAllowance(3000.0, 900.0, BudgetPeriod.Monthly, now)
        assertEquals(100.0, expected, 0.01)
        val summary = AdvisorLogic.buildBudgetContextSummary(state, now)
        assertTrue(summary, summary.contains("~${BudgetLogic.formatPeso(expected)}/day left"))
    }

    @Test
    fun importDerivesLevelFromXpInsteadOfTrustingFile() {
        val tampered = "BUDGET=3000\nTOTAL_XP=50\nLEVEL=9\n"
        assertEquals(1, SaveFileCodec.parse(tampered).level)

        val consistent = "TOTAL_XP=300\nLEVEL=1\n"
        assertEquals(3, SaveFileCodec.parse(consistent).level)
    }

    @Test
    fun removedThemesFallBackToDark() {
        assertEquals(ThemeName.Dark, ThemeName.fromStringOrDark("Midnight Blue"))
        assertEquals(ThemeName.Dark, ThemeName.fromStringOrDark("Warm Sunset"))
        assertEquals(ThemeName.DarkAmoled, ThemeName.fromStringOrDark("dark amoled"))
        assertEquals(ThemeName.Dark, SaveFileCodec.parse("THEME=Forest Green\n").theme)
        assertEquals(ThemeName.Light, SaveFileCodec.parse("THEME=Light\n").theme)
    }

    private fun exp(date: String, amount: Double = 50.0) =
        BudgetLogic.createExpense("x", amount, ExpenseCategory.Food, NeedWant.Need, date)

    @Test
    fun loggingStreakCountsConsecutiveDays() {
        val today = LocalDate.of(2026, 12, 5)
        assertEquals(0, Gamification.loggingStreak(emptyList(), today))
        // Logged today and the 2 days before, gap on Dec 2
        val withToday = listOf(exp("2026-12-05"), exp("2026-12-04"), exp("2026-12-03"), exp("2026-12-01"))
        assertEquals(3, Gamification.loggingStreak(withToday, today))
        // Nothing today yet: streak still counts from yesterday
        val noToday = listOf(exp("2026-12-04"), exp("2026-12-03"))
        assertEquals(2, Gamification.loggingStreak(noToday, today))
        // Last log 2 days ago: streak is broken
        assertEquals(0, Gamification.loggingStreak(listOf(exp("2026-12-03")), today))
        // Several expenses on one day count once
        assertEquals(1, Gamification.loggingStreak(listOf(exp("2026-12-05"), exp("2026-12-05")), today))
    }

    @Test
    fun underBudgetWeekNeedsEnoughLoggedDaysAndLowSpending() {
        val today = LocalDate.of(2026, 11, 10) // 30-day month, P3000 budget -> P100/day, P700 for the week
        val base = AppState(monthlyBudget = 3000.0, budgetPeriod = BudgetPeriod.Monthly)
        val fourDays = listOf("2026-11-09", "2026-11-08", "2026-11-07", "2026-11-06").map { exp(it, 100.0) }
        assertTrue(Gamification.underBudgetLastWeek(base.copy(expenses = fourDays), today))
        // Only 3 logged days
        assertFalse(Gamification.underBudgetLastWeek(base.copy(expenses = fourDays.take(3)), today))
        // Over budget: P800 > P700
        val overspent = fourDays + exp("2026-11-05", 400.0)
        assertFalse(Gamification.underBudgetLastWeek(base.copy(expenses = overspent), today))
        // Today's spending doesn't count toward the past week
        val withToday = fourDays + exp("2026-11-10", 5000.0)
        assertTrue(Gamification.underBudgetLastWeek(base.copy(expenses = withToday), today))
    }

    @Test
    fun achievementsUnlockOnceAndOnlyWhenEarned() {
        val today = LocalDate.of(2026, 12, 5)
        val fresh = AppState()
        assertTrue(Gamification.newlyEarned(fresh, emptySet(), today).isEmpty())

        val state = AppState(
            expenses = listOf(exp("2026-12-05"), exp("2026-12-04"), exp("2026-12-03")),
            currentSavings = 1500.0,
            level = 5
        )
        val earnedIds = Gamification.newlyEarned(state, emptySet(), today).map { it.id }.toSet()
        assertEquals(setOf("first_expense", "streak_3", "saved_1000", "level_5"), earnedIds)

        // Already unlocked ones aren't returned again
        assertTrue(Gamification.newlyEarned(state, earnedIds, today).isEmpty())

        // Every achievement has a unique id and positive reward
        val ids = Gamification.ACHIEVEMENTS.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(Gamification.ACHIEVEMENTS.all { it.xpReward > 0 })
    }

    @Test
    fun reminderDelayTargetsNextOccurrence() {
        val evening = LocalDateTime.of(2026, 12, 5, 18, 30)
        assertEquals(90L * 60 * 1000, ReminderLogic.millisUntilNext(20, 0, evening))
        // Time already passed today -> tomorrow
        val late = LocalDateTime.of(2026, 12, 5, 21, 0)
        assertEquals(23L * 60 * 60 * 1000, ReminderLogic.millisUntilNext(20, 0, late))
        // Exactly at the time -> tomorrow, not 0
        val exact = LocalDateTime.of(2026, 12, 5, 20, 0)
        assertEquals(24L * 60 * 60 * 1000, ReminderLogic.millisUntilNext(20, 0, exact))
    }

    @Test
    fun noSpendDaysCountTowardStreakAndWeeklyAchievement() {
        val today = LocalDate.of(2026, 12, 5)
        // Expense today and Dec 3, no-spend on Dec 4 -> unbroken 3-day streak
        val expenses = listOf(exp("2026-12-05"), exp("2026-12-03"))
        assertEquals(1, Gamification.loggingStreak(expenses, today))
        assertEquals(3, Gamification.loggingStreak(expenses, today, setOf("2026-12-04")))
        // A no-spend mark today counts as logged
        assertTrue(Gamification.loggedOn(emptyList(), today, setOf("2026-12-05")))
        assertFalse(Gamification.loggedOn(emptyList(), today))

        // Weekly achievement: 2 expense days + 2 no-spend days = 4 logged days
        val weekToday = LocalDate.of(2026, 11, 10)
        val state = AppState(
            monthlyBudget = 3000.0,
            expenses = listOf(exp("2026-11-09", 100.0), exp("2026-11-08", 100.0)),
            noSpendDays = setOf("2026-11-07", "2026-11-06")
        )
        assertTrue(Gamification.underBudgetLastWeek(state, weekToday))
        assertFalse(Gamification.underBudgetLastWeek(state.copy(noSpendDays = setOf("2026-11-07")), weekToday))

        // Zero Hero unlocks at 3 no-spend days
        val zero = AppState(noSpendDays = setOf("2026-12-01", "2026-12-02", "2026-12-03"))
        assertTrue(Gamification.newlyEarned(zero, emptySet(), today).any { it.id == "no_spend_3" })
    }

    @Test
    fun goTymeParserReadsGoalSaveNotifications() {
        val deposit = GoTymeParser.parse(
            "GoalSave: Funds deposited",
            "You've transferred P3.59 from your Deposit account...5983 to GoalSave Ram. 07 Dec 12:14."
        )
        assertTrue(deposit is GoTymeParseResult.Transfer)
        val d = (deposit as GoTymeParseResult.Transfer).transfer
        assertEquals(TransferDirection.INTO_SAVINGS, d.direction)
        assertEquals(3.59, d.amount, 0.001)
        assertEquals("Ram", d.goalName)
        assertEquals("07 Dec 12:14", d.timestampText)

        val withdraw = GoTymeParser.parse(
            "GoalSave: Funds transferred",
            "You've transferred P3.59 from GoalSave Ram to your Deposit account...5983. 07 Dec 12:15."
        ) as GoTymeParseResult.Transfer
        assertEquals(TransferDirection.OUT_OF_SAVINGS, withdraw.transfer.direction)
        assertEquals("07 Dec 12:15", withdraw.transfer.timestampText)

        // Thousands separators and multi-word goal names
        val big = GoTymeParser.parse(
            "GoalSave: Funds deposited",
            "You've transferred P1,250.00 from your Deposit account...5983 to GoalSave New Phone. 08 Dec 09:05."
        ) as GoTymeParseResult.Transfer
        assertEquals(1250.0, big.transfer.amount, 0.001)
        assertEquals("New Phone", big.transfer.goalName)

        // Other notifications are ignored; GoalSave ones in an unknown format are flagged
        assertEquals(GoTymeParseResult.NotGoalSave, GoTymeParser.parse("Card payment", "You paid P100.00"))
        assertEquals(GoTymeParseResult.Unreadable, GoTymeParser.parse("GoalSave: Interest earned", "You earned interest!"))

        // The account number never ends up in the stored key
        assertFalse(d.key.contains("5983"))
    }

    @Test
    fun goTymeSyncAppliesOnceAndUndoesExactly() {
        val transfer = GoTymeTransfer(TransferDirection.INTO_SAVINGS, 500.0, "Ram", "07 Dec 12:14")
        val start = GoTymeSync.Totals(savings = 100.0, totalXP = 40, log = emptyList())

        val (afterDeposit, record) = GoTymeSync.apply(start, transfer, nowMs = 1L)!!
        assertEquals(600.0, afterDeposit.savings, 0.001)
        assertEquals(90, afterDeposit.totalXP) // +50 XP for P500
        assertEquals(50, record.xpDelta)

        // Same notification again -> ignored
        assertNull(GoTymeSync.apply(afterDeposit, transfer, nowMs = 2L))

        // Undo restores the exact starting point, and only once
        val undone = GoTymeSync.undo(afterDeposit, record.id)!!
        assertEquals(100.0, undone.savings, 0.001)
        assertEquals(40, undone.totalXP)
        assertNull(GoTymeSync.undo(undone, record.id))
        // An undone transfer still counts as seen, so a re-posted notification won't re-add it
        assertNull(GoTymeSync.apply(undone, transfer, nowMs = 3L))

        // Withdrawals: capped at what the app knows you have, XP can't go negative
        val out = GoTymeTransfer(TransferDirection.OUT_OF_SAVINGS, 300.0, "Ram", "07 Dec 12:20")
        val (afterOut, outRecord) = GoTymeSync.apply(GoTymeSync.Totals(200.0, 50, emptyList()), out, 4L)!!
        assertEquals(0.0, afterOut.savings, 0.001)
        assertEquals(200.0, outRecord.amount, 0.001)
        assertEquals(0, afterOut.totalXP)
        assertEquals(-50, outRecord.xpDelta)
        val outUndone = GoTymeSync.undo(afterOut, outRecord.id)!!
        assertEquals(200.0, outUndone.savings, 0.001)
        assertEquals(50, outUndone.totalXP)
    }
}
