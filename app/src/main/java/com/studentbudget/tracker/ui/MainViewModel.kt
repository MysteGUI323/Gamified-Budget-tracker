package com.studentbudget.tracker.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.studentbudget.tracker.data.ai.BudgetAdvisorService
import com.studentbudget.tracker.data.ai.ChatStreamEvent
import com.studentbudget.tracker.data.local.BudgetDatabase
import com.studentbudget.tracker.data.local.BudgetPreferences
import com.studentbudget.tracker.data.local.ExpenseEntity
import com.studentbudget.tracker.data.repository.BudgetRepository
import com.studentbudget.tracker.domain.AdvisorLogic
import com.studentbudget.tracker.data.gotyme.GoTymeNotifier
import com.studentbudget.tracker.data.reminder.DailyReminder
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.domain.Gamification
import com.studentbudget.tracker.widget.BudgetWidget
import com.studentbudget.tracker.domain.SaveFileCodec
import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.BudgetPeriod
import com.studentbudget.tracker.model.ChatMessage
import com.studentbudget.tracker.model.ChatRole
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.model.QuickTipsResult
import com.studentbudget.tracker.model.ThemeName
import com.studentbudget.tracker.model.TrackingMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AdvisorChatUiState {
    data object Idle : AdvisorChatUiState
    data object Loading : AdvisorChatUiState
    data class Streaming(val partialText: String) : AdvisorChatUiState
    data class Error(val message: String) : AdvisorChatUiState
}

sealed interface QuickTipsUiState {
    data object Idle : QuickTipsUiState
    data object Loading : QuickTipsUiState
    data class Success(val result: QuickTipsResult) : QuickTipsUiState
    data class Error(val message: String) : QuickTipsUiState
}

enum class SavingsToastVariant {
    XP,
    LEVEL_UP,
    WITHDRAW,
    LEVEL_DOWN
}

data class SavingsToast(
    val message: String,
    val variant: SavingsToastVariant
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "MainViewModel"
    }

    private val database = BudgetDatabase.getInstance(application)
    private val prefs = BudgetPreferences(application)
    private val repository = BudgetRepository(database.budgetDao(), prefs)
    private val advisorService = BudgetAdvisorService()

    val appState: StateFlow<AppState> = repository.appStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppState()
    )

    val chatMessages: StateFlow<List<ChatMessage>> = repository.chatMessagesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _advisorChatState = MutableStateFlow<AdvisorChatUiState>(AdvisorChatUiState.Idle)
    val advisorChatState: StateFlow<AdvisorChatUiState> = _advisorChatState.asStateFlow()

    private val _quickTipsState = MutableStateFlow<QuickTipsUiState>(QuickTipsUiState.Idle)
    val quickTipsState: StateFlow<QuickTipsUiState> = _quickTipsState.asStateFlow()

    private val _useWebSearch = MutableStateFlow(true)
    val useWebSearch: StateFlow<Boolean> = _useWebSearch.asStateFlow()

    private val _savingsToast = MutableStateFlow<SavingsToast?>(null)
    val savingsToast: StateFlow<SavingsToast?> = _savingsToast.asStateFlow()

    private val _levelFlash = MutableStateFlow(false)
    val levelFlash: StateFlow<Boolean> = _levelFlash.asStateFlow()

    /** One-off snackbar messages (achievement unlocks). Buffered until the UI collects them. */
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    private suspend fun checkAchievements(state: AppState) {
        val earned = Gamification.newlyEarned(state, state.unlockedAchievements)
        if (earned.isEmpty()) return
        val result = repository.unlockAchievements(earned)
        if (result.unlocked.isEmpty()) return
        val totalXp = result.unlocked.sumOf { it.xpReward }
        val message = if (result.unlocked.size == 1) {
            val a = result.unlocked.first()
            "${a.emoji} Achievement unlocked: ${a.title} (+${a.xpReward} XP)"
        } else {
            "🏅 ${result.unlocked.size} achievements unlocked! +$totalXp XP"
        }
        _messages.trySend(message)
        if (result.leveledUp) {
            triggerLevelFlash()
            _levelUpCelebration.value = result.newLevel
        }
    }

    /** Marks today as a no-spend day (or undoes it). */
    fun setNoSpendToday(noSpend: Boolean) {
        viewModelScope.launch {
            repository.setNoSpendDay(BudgetLogic.todayISO(), noSpend)
        }
    }

    // GoTyme sync
    fun setGoTymeSync(enabled: Boolean) {
        viewModelScope.launch { repository.setGoTymeSync(enabled) }
    }

    fun undoGoTymeTransfer(id: String) {
        viewModelScope.launch {
            if (repository.undoGoTymeTransfer(id)) {
                GoTymeNotifier.cancel(getApplication<Application>(), id)
            }
        }
    }

    fun dismissGoTymeIssue() {
        viewModelScope.launch { repository.setGoTymeIssue("") }
    }

    // Daily reminder
    fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.setReminder(enabled, hour, minute)
            val context = getApplication<Application>()
            if (enabled) {
                DailyReminder.schedule(context, hour, minute)
            } else {
                DailyReminder.cancel(context)
            }
        }
    }

    /** The last deleted expense, while its Undo snackbar is showing. */
    private val _deletedExpense = MutableStateFlow<Expense?>(null)
    val deletedExpense: StateFlow<Expense?> = _deletedExpense.asStateFlow()
    private var pendingRestore: ExpenseEntity? = null

    /** Holds the new level while the level-up celebration is showing. */
    private val _levelUpCelebration = MutableStateFlow<Int?>(null)
    val levelUpCelebration: StateFlow<Int?> = _levelUpCelebration.asStateFlow()

    // Declared after every property above, so they are all initialized first.
    init {
        // React to every data change: unlock achievements and refresh the home-screen widget.
        viewModelScope.launch {
            var lastLevel: Int? = null
            repository.appStateFlow.collect { state ->
                // Celebrate level-ups from any source (manual deposits, achievements, GoTyme sync).
                val previous = lastLevel
                if (previous != null && state.level > previous) {
                    triggerLevelFlash()
                    _levelUpCelebration.value = state.level
                }
                lastLevel = state.level
                checkAchievements(state)
                BudgetWidget.refresh(getApplication<Application>())
            }
        }
    }

    // Expenses
    fun addExpense(
        description: String,
        amount: Double,
        category: ExpenseCategory,
        needWant: NeedWant,
        date: String
    ) {
        viewModelScope.launch {
            repository.addExpense(description, amount, category, needWant, date)
        }
    }

    fun updateExpense(
        existing: Expense,
        description: String,
        amount: Double,
        category: ExpenseCategory,
        needWant: NeedWant,
        date: String
    ) {
        viewModelScope.launch {
            repository.updateExpense(existing, description, amount, category, needWant, date)
        }
    }

    fun removeExpense(id: String) {
        viewModelScope.launch {
            val stored = repository.removeExpense(id) ?: return@launch
            pendingRestore = stored
            _deletedExpense.value = stored.toDomain()
        }
    }

    /** Restores the most recently deleted expense (from the Undo snackbar). */
    fun undoRemoveExpense() {
        val stored = pendingRestore ?: return
        pendingRestore = null
        _deletedExpense.value = null
        viewModelScope.launch {
            repository.restoreExpense(stored)
        }
    }

    fun dismissDeletedExpense() {
        pendingRestore = null
        _deletedExpense.value = null
    }

    fun clearExpenses() {
        viewModelScope.launch {
            repository.clearExpenses()
        }
    }

    // Budget
    fun setBudgetConfig(
        amount: Double,
        period: BudgetPeriod,
        needsPercent: Double? = null
    ) {
        viewModelScope.launch {
            repository.setBudgetConfig(amount, period, needsPercent)
        }
    }

    fun setTrackingMode(mode: TrackingMode) {
        viewModelScope.launch {
            repository.setTrackingMode(mode)
        }
    }

    // Savings & Gamification
    fun setSavingsGoal(goal: Double) {
        viewModelScope.launch {
            repository.setSavingsGoal(goal)
        }
    }

    fun depositSavings(amount: Double) {
        viewModelScope.launch {
            val result = repository.depositSavings(appState.value, amount)
            if (result.leveledUp) {
                triggerLevelFlash()
                _levelUpCelebration.value = result.newLevel
                showSavingsToast(
                    SavingsToast(
                        message = "⬆ LEVEL UP! Now Level ${result.newLevel} — ${BudgetLogic.getRankTitle(result.newLevel)}",
                        variant = SavingsToastVariant.LEVEL_UP
                    )
                )
            } else {
                showSavingsToast(
                    SavingsToast(
                        message = if (result.xpEarned > 0) {
                            "⚡ +${result.xpEarned} XP earned!"
                        } else {
                            "💰 Saved! Deposit ₱10 or more to earn XP."
                        },
                        variant = SavingsToastVariant.XP
                    )
                )
            }
        }
    }

    fun withdrawSavings(amount: Double) {
        viewModelScope.launch {
            val result = repository.withdrawSavings(appState.value, amount)
            if (result.leveledDown) {
                showSavingsToast(
                    SavingsToast(
                        message = "⬇ LEVEL DOWN! Back to Level ${result.newLevel} — ${BudgetLogic.getRankTitle(result.newLevel)}",
                        variant = SavingsToastVariant.LEVEL_DOWN
                    )
                )
            } else {
                showSavingsToast(
                    SavingsToast(
                        message = "📤 Withdrawal recorded. XP deducted.",
                        variant = SavingsToastVariant.WITHDRAW
                    )
                )
            }
        }
    }

    fun dismissLevelUpCelebration() {
        _levelUpCelebration.value = null
    }

    private fun triggerLevelFlash() {
        viewModelScope.launch {
            _levelFlash.value = true
            delay(950)
            _levelFlash.value = false
        }
    }

    private fun showSavingsToast(toast: SavingsToast) {
        viewModelScope.launch {
            _savingsToast.value = toast
            delay(2500)
            if (_savingsToast.value == toast) {
                _savingsToast.value = null
            }
        }
    }

    fun addSavingsGoal(name: String, targetAmount: Double) {
        viewModelScope.launch {
            repository.addSavingsGoal(name, targetAmount)
        }
    }

    fun removeSavingsGoal(id: String) {
        viewModelScope.launch {
            repository.removeSavingsGoal(id)
        }
    }

    fun claimSavingsGoal(id: String) {
        viewModelScope.launch {
            repository.claimSavingsGoal(appState.value, id)
        }
    }

    // Settings, Themes, Backup & Admin
    fun applyTheme(theme: ThemeName) {
        viewModelScope.launch {
            repository.setTheme(theme)
        }
    }

    fun serializeSaveFile(): String = SaveFileCodec.serialize(appState.value)

    fun importSaveFile(content: String): AppState {
        val restored = SaveFileCodec.parse(content)
        viewModelScope.launch {
            repository.importState(restored)
        }
        return restored
    }

    fun resetSavings() {
        viewModelScope.launch { repository.resetSavings() }
    }

    fun resetXP() {
        viewModelScope.launch { repository.resetXP() }
    }

    fun resetSavingsAndXP() {
        viewModelScope.launch { repository.resetSavingsAndXP() }
    }

    fun fullReset() {
        viewModelScope.launch { repository.fullReset() }
    }

    // AI Budget Advisor
    fun toggleWebSearch() {
        _useWebSearch.value = !_useWebSearch.value
    }

    fun dismissAdvisorError() {
        if (_advisorChatState.value is AdvisorChatUiState.Error) {
            _advisorChatState.value = AdvisorChatUiState.Idle
        }
        if (_quickTipsState.value is QuickTipsUiState.Error) {
            _quickTipsState.value = QuickTipsUiState.Idle
        }
    }

    fun dismissQuickTips() {
        _quickTipsState.value = QuickTipsUiState.Idle
    }

    fun fetchQuickTips() {
        if (_quickTipsState.value is QuickTipsUiState.Loading) return
        viewModelScope.launch {
            _quickTipsState.value = QuickTipsUiState.Loading
            try {
                val summaryContext = AdvisorLogic.buildBudgetContextSummary(appState.value)
                val result = advisorService.fetchQuickTips(summaryContext)
                _quickTipsState.value = QuickTipsUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quick tips timed out", e)
                _quickTipsState.value = QuickTipsUiState.Error(
                    "Quick check-in timed out after 60 seconds. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quick tips failed", e)
                _quickTipsState.value = QuickTipsUiState.Error(
                    e.localizedMessage ?: "Could not load quick budget tips."
                )
            }
        }
    }

    fun sendAdvisorMessage(rawText: String, replaceLastIfUser: Boolean = false) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        if (_advisorChatState.value is AdvisorChatUiState.Loading ||
            _advisorChatState.value is AdvisorChatUiState.Streaming
        ) {
            return
        }

        val currentMessages = chatMessages.value
        val baseMessages = if (
            replaceLastIfUser &&
            currentMessages.lastOrNull()?.role == ChatRole.USER
        ) {
            currentMessages.dropLast(1)
        } else {
            currentMessages
        }

        val lastUserToReplace = if (replaceLastIfUser && currentMessages.lastOrNull()?.role == ChatRole.USER) {
            currentMessages.last()
        } else {
            null
        }

        val userMessage = ChatMessage(
            id = "msg-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(5)}",
            role = ChatRole.USER,
            text = trimmed,
            timestampEpochMs = System.currentTimeMillis()
        )

        val searchEnabled = _useWebSearch.value
        val budgetContext = AdvisorLogic.buildBudgetContextSummary(appState.value)

        viewModelScope.launch {
            if (lastUserToReplace != null) {
                repository.deleteChatMessage(lastUserToReplace.id)
            }
            repository.upsertChatMessage(userMessage)

            _advisorChatState.value = AdvisorChatUiState.Loading
            try {
                advisorService.streamChatReply(
                    priorMessages = baseMessages,
                    latestUserText = trimmed,
                    budgetContext = budgetContext,
                    useSearch = searchEnabled
                ).collect { event ->
                    when (event) {
                        is ChatStreamEvent.Chunk -> {
                            _advisorChatState.value = AdvisorChatUiState.Streaming(event.accumulatedText)
                        }
                        is ChatStreamEvent.Completed -> {
                            val assistantMessage = ChatMessage(
                                id = "msg-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(5)}",
                                role = ChatRole.ASSISTANT,
                                text = event.fullText,
                                timestampEpochMs = System.currentTimeMillis(),
                                sources = event.sources,
                                modelUsed = event.modelUsed,
                                searchUsed = searchEnabled
                            )
                            repository.upsertChatMessage(assistantMessage)
                            _advisorChatState.value = AdvisorChatUiState.Idle
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Advisor chat timed out", e)
                _advisorChatState.value = AdvisorChatUiState.Error(
                    "Request timed out after 60 seconds. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Advisor chat failed", e)
                _advisorChatState.value = AdvisorChatUiState.Error(
                    e.localizedMessage ?: "Unable to reach the Budget Advisor right now."
                )
            }
        }
    }

    fun clearAdvisorChat() {
        viewModelScope.launch {
            repository.clearChatHistory()
            _advisorChatState.value = AdvisorChatUiState.Idle
        }
    }
}
