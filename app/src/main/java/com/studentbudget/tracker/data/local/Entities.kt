package com.studentbudget.tracker.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.studentbudget.tracker.model.ChatMessage
import com.studentbudget.tracker.model.ChatRole
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.GroundingSource
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.model.SavingsGoal
import kotlinx.serialization.json.Json

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val description: String,
    val amount: Double,
    val category: String,
    val date: String,
    val needWant: String,
    val createdOrder: Long
) {
    fun toDomain(): Expense = Expense(
        id = id,
        description = description,
        amount = amount,
        category = ExpenseCategory.fromStringOrOther(category),
        date = date,
        needWant = NeedWant.fromStringOrNeed(needWant)
    )

    companion object {
        fun fromDomain(expense: Expense, order: Long): ExpenseEntity = ExpenseEntity(
            id = expense.id,
            description = expense.description,
            amount = expense.amount,
            category = expense.category.displayName,
            date = expense.date,
            needWant = expense.needWant.label,
            createdOrder = order
        )
    }
}

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmount: Double,
    val achieved: Boolean,
    val createdOrder: Long
) {
    fun toDomain(): SavingsGoal = SavingsGoal(
        id = id,
        name = name,
        targetAmount = targetAmount,
        achieved = achieved
    )

    companion object {
        fun fromDomain(goal: SavingsGoal, order: Long): SavingsGoalEntity = SavingsGoalEntity(
            id = goal.id,
            name = goal.name,
            targetAmount = goal.targetAmount,
            achieved = goal.achieved,
            createdOrder = order
        )
    }
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val text: String,
    val timestampEpochMs: Long,
    val sourcesJson: String,
    val modelUsed: String?,
    val searchUsed: Boolean
) {
    fun toDomain(json: Json): ChatMessage {
        val parsedSources = try {
            if (sourcesJson.isBlank()) emptyList()
            else json.decodeFromString<List<GroundingSource>>(sourcesJson)
        } catch (_: Exception) {
            emptyList()
        }
        return ChatMessage(
            id = id,
            role = if (role == "USER") ChatRole.USER else ChatRole.ASSISTANT,
            text = text,
            timestampEpochMs = timestampEpochMs,
            sources = parsedSources,
            modelUsed = modelUsed,
            searchUsed = searchUsed
        )
    }

    companion object {
        fun fromDomain(msg: ChatMessage, json: Json): ChatMessageEntity = ChatMessageEntity(
            id = msg.id,
            role = msg.role.name,
            text = msg.text,
            timestampEpochMs = msg.timestampEpochMs,
            sourcesJson = json.encodeToString(msg.sources),
            modelUsed = msg.modelUsed,
            searchUsed = msg.searchUsed
        )
    }
}
