package com.studentbudget.tracker.domain

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

enum class TransferDirection {
    INTO_SAVINGS,
    OUT_OF_SAVINGS
}

/** One GoalSave transfer read from a GoTyme notification. */
data class GoTymeTransfer(
    val direction: TransferDirection,
    val amount: Double,
    val goalName: String,
    /** As printed by GoTyme, e.g. "07 Dec 12:14". */
    val timestampText: String
) {
    /** Same transfer -> same key, so a re-posted notification is never counted twice. */
    val key: String
        get() = listOf(
            direction.name,
            String.format(Locale.US, "%.2f", amount),
            goalName.lowercase(Locale.US),
            timestampText
        ).joinToString("|")
}

sealed interface GoTymeParseResult {
    data class Transfer(val transfer: GoTymeTransfer) : GoTymeParseResult
    /** Not a GoalSave notification; ignore it. */
    data object NotGoalSave : GoTymeParseResult
    /** Looks like GoalSave, but the text didn't match the known format. */
    data object Unreadable : GoTymeParseResult
}

/** A transfer that was applied to the app's savings. Stored so it can be undone. */
@Serializable
data class GoTymeSyncRecord(
    val id: String,
    val direction: TransferDirection,
    /** Amount actually added or removed in the app (withdrawals can't go below ₱0). */
    val amount: Double,
    /** XP actually added (positive) or removed (negative). */
    val xpDelta: Int,
    val timestampText: String,
    val syncedAtMs: Long,
    val undone: Boolean = false
)

object GoTymeParser {
    private const val AMOUNT = """(?:PHP|P|₱)\s?([\d,]+(?:\.\d{1,2})?)"""
    private const val WHEN = """(\d{1,2}\s+[A-Za-z]{3,9}\s+\d{1,2}:\d{2})"""

    // "You've transferred P3.59 from your Deposit account...5983 to GoalSave Ram. 07 Dec 12:14."
    private val intoSavings = Regex(
        """transferred\s+$AMOUNT\s+from\s+your\s+deposit\s+account.*?\s+to\s+GoalSave\s+(.+?)\.\s*$WHEN""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You've transferred P3.59 from GoalSave Ram to your Deposit account...5983. 07 Dec 12:15."
    private val outOfSavings = Regex(
        """transferred\s+$AMOUNT\s+from\s+GoalSave\s+(.+?)\s+to\s+your\s+deposit\s+account.*?\.\s*$WHEN""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    fun looksLikeGoalSave(title: String?): Boolean =
        title?.trim()?.startsWith("GoalSave", ignoreCase = true) == true

    fun parse(title: String?, text: String?): GoTymeParseResult {
        if (!looksLikeGoalSave(title)) return GoTymeParseResult.NotGoalSave
        val body = text?.trim().orEmpty()
        if (body.isEmpty()) return GoTymeParseResult.Unreadable

        val into = intoSavings.find(body)
        val out = outOfSavings.find(body)
        val (direction, match) = when {
            into != null -> TransferDirection.INTO_SAVINGS to into
            out != null -> TransferDirection.OUT_OF_SAVINGS to out
            else -> return GoTymeParseResult.Unreadable
        }
        val amount = match.groupValues[1].replace(",", "").toDoubleOrNull()
        if (amount == null || amount <= 0.0) return GoTymeParseResult.Unreadable
        return GoTymeParseResult.Transfer(
            GoTymeTransfer(
                direction = direction,
                amount = amount,
                goalName = match.groupValues[2].trim(),
                timestampText = match.groupValues[3].replace(Regex("\\s+"), " ").trim()
            )
        )
    }
}

/** Savings/XP math for synced transfers, kept pure so it can be unit-tested. */
object GoTymeSync {
    const val MAX_LOG_SIZE = 30

    data class Totals(val savings: Double, val totalXP: Int, val log: List<GoTymeSyncRecord>)

    /** Applies [transfer], or returns null if it was already synced. */
    fun apply(current: Totals, transfer: GoTymeTransfer, nowMs: Long): Pair<Totals, GoTymeSyncRecord>? {
        if (current.log.any { it.id == transfer.key }) return null

        val appliedAmount: Double
        val newSavings: Double
        val newXP: Int
        when (transfer.direction) {
            TransferDirection.INTO_SAVINGS -> {
                appliedAmount = transfer.amount
                newSavings = current.savings + appliedAmount
                newXP = current.totalXP + BudgetLogic.calcXPForAmount(appliedAmount)
            }
            TransferDirection.OUT_OF_SAVINGS -> {
                appliedAmount = min(transfer.amount, current.savings)
                newSavings = current.savings - appliedAmount
                val penalty = if (appliedAmount > 0.0) max(1, floor(appliedAmount).toInt()) else 0
                newXP = max(0, current.totalXP - penalty)
            }
        }

        val record = GoTymeSyncRecord(
            id = transfer.key,
            direction = transfer.direction,
            amount = appliedAmount,
            xpDelta = newXP - current.totalXP,
            timestampText = transfer.timestampText,
            syncedAtMs = nowMs
        )
        return Totals(newSavings, newXP, (current.log + record).takeLast(MAX_LOG_SIZE)) to record
    }

    /** Reverses a synced transfer, or returns null if it's unknown or already undone. */
    fun undo(current: Totals, id: String): Totals? {
        val record = current.log.firstOrNull { it.id == id && !it.undone } ?: return null
        val newSavings = when (record.direction) {
            TransferDirection.INTO_SAVINGS -> max(0.0, current.savings - record.amount)
            TransferDirection.OUT_OF_SAVINGS -> current.savings + record.amount
        }
        val newXP = max(0, current.totalXP - record.xpDelta)
        val newLog = current.log.map { if (it.id == id) it.copy(undone = true) else it }
        return Totals(newSavings, newXP, newLog)
    }
}
