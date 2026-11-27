import { useEffect, useState } from 'react';
import type {
  AppState,
  BudgetPeriod,
  ChatMessage,
  ExpenseCategory,
  NavTab,
  NeedWant,
  ThemeName,
  TrackingMode,
} from './types';
import {
  DEFAULT_STATE,
  applyClaimSavingsGoal,
  applyDepositSavings,
  applyUpdateExpense,
  applyWithdrawSavings,
  calcXPForAmount,
  computeLevelFromXP,
  createExpense,
  loadState,
  saveState,
} from './store';
import {
  clearChatHistory,
  loadChatHistory,
  saveChatHistory,
} from './advisor';
import { ExpenseView } from './components/ExpenseView';
import { BudgetView } from './components/BudgetView';
import { SavingsView } from './components/SavingsView';
import { HistoryView } from './components/HistoryView';
import { AdvisorView } from './components/AdvisorView';
import { SettingsView } from './components/SettingsView';

const NAV_ITEMS: { key: NavTab; label: string }[] = [
  { key: 'EXPENSES', label: '💸 Expenses' },
  { key: 'BUDGET', label: '💰 Budget' },
  { key: 'SAVINGS', label: '🎯 Savings' },
  { key: 'HISTORY', label: '📊 History' },
  { key: 'ADVISOR', label: '💬 Advisor' },
];

export function App() {
  const [state, setState] = useState<AppState>(() => loadState());
  const [activeTab, setActiveTab] = useState<NavTab>('EXPENSES');
  const [chatMessages, setChatMessages] = useState<ChatMessage[]>(() =>
    loadChatHistory()
  );

  useEffect(() => {
    saveState(state);
    document.documentElement.setAttribute('data-theme', state.theme);
  }, [state]);

  useEffect(() => {
    saveChatHistory(chatMessages);
  }, [chatMessages]);

  const handleClearChat = () => {
    setChatMessages([]);
    clearChatHistory();
  };

  const handleAddExpense = (
    description: string,
    amount: number,
    category: ExpenseCategory,
    needWant: NeedWant
  ) => {
    const newExpense = createExpense(description, amount, category, needWant);
    setState((prev) => ({
      ...prev,
      expenses: [...prev.expenses, newExpense],
    }));
  };

  const handleUpdateExpense = (
    id: string,
    description: string,
    amount: number,
    category: ExpenseCategory,
    needWant: NeedWant
  ) => {
    setState((prev) =>
      applyUpdateExpense(prev, id, description, amount, category, needWant)
    );
  };

  const handleRemoveExpense = (id: string) => {
    setState((prev) => ({
      ...prev,
      expenses: prev.expenses.filter((e) => e.id !== id),
    }));
  };

  const handleClearExpenses = () => {
    setState((prev) => ({
      ...prev,
      expenses: [],
    }));
  };

  const handleSetBudgetConfig = (
    amount: number,
    period: BudgetPeriod,
    needsPercent?: number
  ) => {
    setState((prev) => ({
      ...prev,
      budgetPeriod: period,
      monthlyBudget: amount,
      needsPercent:
        typeof needsPercent === 'number'
          ? Math.max(0, Math.min(100, needsPercent))
          : prev.needsPercent,
    }));
  };

  const handleSetTrackingMode = (mode: TrackingMode) => {
    setState((prev) => ({ ...prev, trackingMode: mode }));
  };

  const handleSetSavingsGoal = (goal: number) => {
    setState((prev) => ({ ...prev, savingsGoal: goal }));
  };

  const handleDepositSavings = (amount: number) => {
    const xpEarned = calcXPForAmount(amount);
    const previewXP = state.totalXP + xpEarned;
    const previewLevel = computeLevelFromXP(previewXP);
    const leveledUp = previewLevel > state.level;

    setState((prev) => applyDepositSavings(prev, amount).nextState);

    return { xpEarned, leveledUp, newLevel: previewLevel };
  };

  const handleWithdrawSavings = (amount: number) => {
    const { leveledDown, newLevel } = applyWithdrawSavings(state, amount);
    setState((prev) => applyWithdrawSavings(prev, amount).nextState);
    return { leveledDown, newLevel };
  };

  const handleAddSavingsGoal = (name: string, targetAmount: number) => {
    setState((prev) => ({
      ...prev,
      savingsGoals: [
        ...prev.savingsGoals,
        {
          id: `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
          name,
          targetAmount,
          achieved: false,
        },
      ],
    }));
  };

  const handleRemoveSavingsGoal = (id: string) => {
    setState((prev) => ({
      ...prev,
      savingsGoals: prev.savingsGoals.filter((g) => g.id !== id),
    }));
  };

  const handleClaimSavingsGoal = (id: string) => {
    setState((prev) => applyClaimSavingsGoal(prev, id));
  };

  const handleApplyTheme = (theme: ThemeName) => {
    setState((prev) => ({ ...prev, theme }));
  };

  const handleImportState = (restored: AppState) => {
    setState(restored);
  };

  const handleResetSavings = () => {
    setState((prev) => ({
      ...prev,
      currentSavings: 0,
      savingsGoal: 1000,
      savingsGoals: [],
    }));
  };

  const handleResetXP = () => {
    setState((prev) => ({
      ...prev,
      totalXP: 0,
      level: 1,
    }));
  };

  const handleResetSavingsAndXP = () => {
    setState((prev) => ({
      ...prev,
      currentSavings: 0,
      savingsGoal: 1000,
      savingsGoals: [],
      totalXP: 0,
      level: 1,
    }));
  };

  const handleFullReset = () => {
    setState((prev) => ({
      ...DEFAULT_STATE,
      theme: prev.theme,
    }));
  };

  return (
    <div
      data-theme={state.theme}
      className="min-h-screen bg-[var(--bg)] text-[var(--text-primary)]"
    >
      {/* Top Navigation Bar */}
      <header className="border-b border-[var(--border)]/50 bg-[var(--header-bg)] px-5 py-2.5">
        <div className="mx-auto flex max-w-[1100px] flex-wrap items-center justify-between gap-3">
          {/* Brand */}
          <div className="flex items-center gap-2">
            <span className="text-2xl leading-none" aria-hidden="true">
              📚
            </span>
            <h1 className="text-xl font-bold text-[var(--accent)]">
              Budget Tracker
            </h1>
          </div>

          {/* Nav Tab Buttons */}
          <nav
            className="flex flex-wrap items-center gap-1.5"
            aria-label="Primary navigation"
          >
            {NAV_ITEMS.map((item) => {
              const active = activeTab === item.key;
              return (
                <button
                  key={item.key}
                  type="button"
                  aria-current={active ? 'page' : undefined}
                  onClick={() => setActiveTab(item.key)}
                  className={`cursor-pointer rounded-[20px] px-4 py-1.5 text-[13px] font-bold transition ${
                    active
                      ? 'bg-[var(--accent)] text-white'
                      : 'bg-[var(--header-bg)] text-[var(--text-secondary)] hover:bg-[var(--card)] hover:text-[var(--text-primary)]'
                  }`}
                >
                  {item.label}
                </button>
              );
            })}
          </nav>

          {/* Gear Icon for Settings */}
          <button
            type="button"
            title="Settings"
            aria-label="Settings"
            aria-current={activeTab === 'SETTINGS' ? 'page' : undefined}
            onClick={() => setActiveTab('SETTINGS')}
            className={`flex cursor-pointer items-center justify-center rounded-[20px] px-2.5 py-1.5 transition ${
              activeTab === 'SETTINGS'
                ? 'bg-[var(--accent)] text-white'
                : 'bg-[var(--header-bg)] text-[var(--text-secondary)] hover:bg-[var(--card)] hover:text-[var(--text-primary)]'
            }`}
          >
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              className="h-5 w-5"
              aria-hidden="true"
            >
              <circle cx="12" cy="12" r="3" />
              <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z" />
            </svg>
          </button>
        </div>
      </header>

      {/* Main Content */}
      <main className="mx-auto max-w-[1100px] p-5">
        {activeTab === 'EXPENSES' && (
          <ExpenseView
            expenses={state.expenses}
            onAddExpense={handleAddExpense}
            onUpdateExpense={handleUpdateExpense}
            onRemoveExpense={handleRemoveExpense}
          />
        )}
        {activeTab === 'BUDGET' && (
          <BudgetView
            expenses={state.expenses}
            budget={state.monthlyBudget}
            budgetPeriod={state.budgetPeriod}
            needsPercent={state.needsPercent}
            trackingMode={state.trackingMode}
            onSetBudgetConfig={handleSetBudgetConfig}
            onSetTrackingMode={handleSetTrackingMode}
          />
        )}
        {activeTab === 'SAVINGS' && (
          <SavingsView
            savingsGoal={state.savingsGoal}
            currentSavings={state.currentSavings}
            savingsGoals={state.savingsGoals}
            totalXP={state.totalXP}
            level={state.level}
            onSetSavingsGoal={handleSetSavingsGoal}
            onDepositSavings={handleDepositSavings}
            onWithdrawSavings={handleWithdrawSavings}
            onAddSavingsGoal={handleAddSavingsGoal}
            onRemoveSavingsGoal={handleRemoveSavingsGoal}
            onClaimSavingsGoal={handleClaimSavingsGoal}
          />
        )}
        {activeTab === 'HISTORY' && (
          <HistoryView
            expenses={state.expenses}
            onClearAll={handleClearExpenses}
          />
        )}
        {activeTab === 'ADVISOR' && (
          <AdvisorView
            state={state}
            messages={chatMessages}
            onMessagesChange={setChatMessages}
            onClearMessages={handleClearChat}
          />
        )}
        {activeTab === 'SETTINGS' && (
          <SettingsView
            state={state}
            currentTheme={state.theme}
            onApplyTheme={handleApplyTheme}
            onImportState={handleImportState}
            onResetSavings={handleResetSavings}
            onResetXP={handleResetXP}
            onResetSavingsAndXP={handleResetSavingsAndXP}
            onFullReset={handleFullReset}
          />
        )}
      </main>
    </div>
  );
}

export default App;
