package com.studentbudget.tracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM expenses ORDER BY createdOrder ASC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllExpenses(expenses: List<ExpenseEntity>)

    @Query("SELECT COUNT(*) FROM expenses WHERE date = :date")
    suspend fun countExpensesOnDate(date: String): Int

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getExpenseById(id: String): ExpenseEntity?

    /** Updates an expense's fields without changing its position (createdOrder). */
    @Query(
        "UPDATE expenses SET description = :description, amount = :amount, category = :category, " +
            "needWant = :needWant, date = :date WHERE id = :id"
    )
    suspend fun updateExpenseFields(
        id: String,
        description: String,
        amount: Double,
        category: String,
        needWant: String,
        date: String
    )

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: String)

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()

    @Query("SELECT * FROM savings_goals ORDER BY createdOrder ASC")
    fun observeSavingsGoals(): Flow<List<SavingsGoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavingsGoal(goal: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSavingsGoals(goals: List<SavingsGoalEntity>)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteSavingsGoalById(id: String)

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAllSavingsGoals()

    @Transaction
    suspend fun replaceAllExpensesAndGoals(
        expenses: List<ExpenseEntity>,
        goals: List<SavingsGoalEntity>
    ) {
        deleteAllExpenses()
        deleteAllSavingsGoals()
        if (expenses.isNotEmpty()) insertAllExpenses(expenses)
        if (goals.isNotEmpty()) insertAllSavingsGoals(goals)
    }

    @Query("SELECT * FROM chat_messages ORDER BY timestampEpochMs ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteChatMessageById(id: String)

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAllChatMessages()

    @Query(
        "DELETE FROM chat_messages WHERE id NOT IN (SELECT id FROM chat_messages ORDER BY timestampEpochMs DESC LIMIT 50)"
    )
    suspend fun trimChatHistory()
}
