package com.studentbudget.tracker.domain

import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.model.TrackingMode
import java.net.URI
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface InlineToken {
    data class Text(val value: String) : InlineToken
    data class Bold(val value: String) : InlineToken
    data class Code(val value: String) : InlineToken
    data class Link(val label: String, val href: String) : InlineToken
}

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val tokens: List<InlineToken>) : MarkdownBlock
    data class UnorderedList(val items: List<List<InlineToken>>) : MarkdownBlock
    data class OrderedList(val items: List<List<InlineToken>>) : MarkdownBlock
    data class Paragraph(val tokens: List<InlineToken>) : MarkdownBlock
}

object AdvisorLogic {
    val STARTER_PROMPTS = listOf(
        "How am I doing on my current budget?",
        "How can I cut spending in my top category?",
        "Find current student discounts or affordable meal ideas in the Philippines",
        "How should I reach my savings goal faster?"
    )

    fun sanitizeSourceUrl(rawUrl: String): String? {
        return try {
            val trimmed = rawUrl.trim()
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            if ((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
                uri.toASCIIString()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun buildBudgetContextSummary(state: AppState, now: LocalDate = LocalDate.now()): String {
        val proratedBudget = BudgetLogic.getProratedBudget(state.monthlyBudget, state.budgetPeriod, now)
        val periodExpenses = BudgetLogic.getPeriodExpenses(state.expenses, state.budgetPeriod, now)
        val spent = periodExpenses.sumOf { it.amount }
        val remaining = proratedBudget - spent
        val dailyAllowance = BudgetLogic.getDailyAllowance(state.monthlyBudget, spent, state.budgetPeriod, now)

        val categoryTotals = ExpenseCategory.entries
            .map { cat ->
                cat to periodExpenses.filter { it.category == cat }.sumOf { it.amount }
            }
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }

        val topCategoriesText = if (categoryTotals.isNotEmpty()) {
            categoryTotals.take(4).joinToString(", ") { (cat, total) ->
                "${cat.displayName}: ${BudgetLogic.formatPeso(total)}"
            }
        } else {
            "None yet"
        }

        val needsSpent = periodExpenses.filter { it.needWant == NeedWant.Need }.sumOf { it.amount }
        val wantsSpent = periodExpenses.filter { it.needWant == NeedWant.Want }.sumOf { it.amount }
        val savingsPct = if (state.savingsGoal > 0.0) {
            ((state.currentSavings / state.savingsGoal) * 100.0).roundToInt()
        } else {
            0
        }
        val activeGoals = state.savingsGoals.count { !it.achieved }
        val achievedGoals = state.savingsGoals.count { it.achieved }

        val lines = mutableListOf(
            "Budget Period: ${state.budgetPeriod.label} (${state.trackingMode.label} mode)",
            "Period Budget Target: ${BudgetLogic.formatPeso(proratedBudget)} (Monthly base: ${BudgetLogic.formatPeso(state.monthlyBudget)})",
            "Spent in Current Period: ${BudgetLogic.formatPeso(spent)} across ${periodExpenses.size} expense(s)",
            if (remaining >= 0.0) {
                "Remaining Budget: ${BudgetLogic.formatPeso(remaining)} (~${BudgetLogic.formatPeso(dailyAllowance)}/day left)"
            } else {
                "Overspent by: ${BudgetLogic.formatPeso(abs(remaining))}"
            },
            "Top Categories This Period: $topCategoriesText"
        )

        if (state.trackingMode == TrackingMode.Advanced) {
            val wantsPercent = (100.0 - state.needsPercent).roundToInt()
            lines.add(
                "Needs/Wants Target Split: ${state.needsPercent.roundToInt()}% Needs / $wantsPercent% Wants"
            )
            lines.add(
                "Actual Needs Spent: ${BudgetLogic.formatPeso(needsSpent)} | Actual Wants Spent: ${BudgetLogic.formatPeso(wantsSpent)}"
            )
        }

        lines.add(
            "Savings Progress: ${BudgetLogic.formatPeso(state.currentSavings)} saved of ${BudgetLogic.formatPeso(state.savingsGoal)} goal ($savingsPct%)"
        )
        lines.add("Savings Sub-goals: $activeGoals active, $achievedGoals claimed")
        lines.add(
            "Gamification Rank: Level ${state.level} (${BudgetLogic.getRankTitle(state.level)}), ${state.totalXP} XP"
        )

        return lines.joinToString("\n")
    }

    private val inlineRegex = Regex("(\\*\\*[^*]+\\*\\*|`[^`]+`|\\[[^\\]]+\\]\\([^)]+\\))")
    private val linkRegex = Regex("^\\[([^\\]]+)\\]\\(([^)]+)\\)$")
    private val headingRegex = Regex("^(#{1,3})\\s+(.+)$")
    private val ulRegex = Regex("^[-*]\\s+")
    private val olRegex = Regex("^\\d+\\.\\s+")

    fun parseInlineTokens(line: String): List<InlineToken> {
        val tokens = mutableListOf<InlineToken>()
        var lastIndex = 0

        for (match in inlineRegex.findAll(line)) {
            if (match.range.first > lastIndex) {
                tokens.add(InlineToken.Text(line.substring(lastIndex, match.range.first)))
            }
            val raw = match.value
            when {
                raw.startsWith("**") && raw.endsWith("**") && raw.length >= 4 -> {
                    tokens.add(InlineToken.Bold(raw.substring(2, raw.length - 2)))
                }
                raw.startsWith("`") && raw.endsWith("`") && raw.length >= 2 -> {
                    tokens.add(InlineToken.Code(raw.substring(1, raw.length - 1)))
                }
                raw.startsWith("[") -> {
                    val linkMatch = linkRegex.matchEntire(raw)
                    if (linkMatch != null) {
                        val label = linkMatch.groupValues[1]
                        val safeHref = sanitizeSourceUrl(linkMatch.groupValues[2])
                        if (safeHref != null) {
                            tokens.add(InlineToken.Link(label, safeHref))
                        } else {
                            tokens.add(InlineToken.Text(label))
                        }
                    } else {
                        tokens.add(InlineToken.Text(raw))
                    }
                }
            }
            lastIndex = match.range.last + 1
        }

        if (lastIndex < line.length) {
            tokens.add(InlineToken.Text(line.substring(lastIndex)))
        }

        return if (tokens.isNotEmpty()) tokens else listOf(InlineToken.Text(line))
    }

    fun parseMarkdownBlocks(text: String): List<MarkdownBlock> {
        val lines = text.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length.coerceAtMost(3)
                blocks.add(
                    MarkdownBlock.Heading(
                        level = level,
                        tokens = parseInlineTokens(headingMatch.groupValues[2])
                    )
                )
                i++
                continue
            }

            if (ulRegex.containsMatchIn(trimmed)) {
                val items = mutableListOf<List<InlineToken>>()
                while (i < lines.size && ulRegex.containsMatchIn(lines[i].trim())) {
                    val cleaned = lines[i].trim().replaceFirst(ulRegex, "")
                    items.add(parseInlineTokens(cleaned))
                    i++
                }
                blocks.add(MarkdownBlock.UnorderedList(items))
                continue
            }

            if (olRegex.containsMatchIn(trimmed)) {
                val items = mutableListOf<List<InlineToken>>()
                while (i < lines.size && olRegex.containsMatchIn(lines[i].trim())) {
                    val cleaned = lines[i].trim().replaceFirst(olRegex, "")
                    items.add(parseInlineTokens(cleaned))
                    i++
                }
                blocks.add(MarkdownBlock.OrderedList(items))
                continue
            }

            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i].trim()
                if (cur.isEmpty() ||
                    headingRegex.matches(cur) ||
                    ulRegex.containsMatchIn(cur) ||
                    olRegex.containsMatchIn(cur)
                ) {
                    break
                }
                paraLines.add(cur)
                i++
            }
            blocks.add(MarkdownBlock.Paragraph(parseInlineTokens(paraLines.joinToString(" "))))
        }

        return blocks
    }
}
