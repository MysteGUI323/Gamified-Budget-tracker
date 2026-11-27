import type {
  AppState,
  BudgetPeriod,
  Expense,
  ExpenseCategory,
  NeedWant,
  SavingsGoal,
  ThemeName,
  TrackingMode,
} from './types';

export const STORAGE_KEY = 'student_budget_tracker_v3';

export const TITLES = [
  '',
  'Broke Boy',
  'Budget Apprentice',
  'Penny Pincher',
  'Frugal Warrior',
  'Savings Knight',
  'Money Mage',
  'Budget Royalty',
  'Wealth Sage',
  'Diamond Saver',
  'Financial Legend',
];

export const PERIOD_DAYS: Record<BudgetPeriod, number> = {
  Weekly: 7,
  Monthly: 30,
  Yearly: 365,
};

export const DEFAULT_STATE: AppState = {
  budgetPeriod: 'Monthly',
  monthlyBudget: 5000,
  needsPercent: 50,
  trackingMode: 'Basic',
  expenses: [],
  savingsGoal: 1000,
  currentSavings: 0,
  savingsGoals: [],
  totalXP: 0,
  level: 1,
  theme: 'Dark',
};

export function todayISO(now: Date = new Date()): string {
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function formatExpenseDate(iso: string): string {
  const [y, m, d] = iso.split('-').map(Number);
  if (!y || !m || !d) return iso;
  const date = new Date(y, m - 1, d);
  return date.toLocaleDateString('en-US', {
    month: 'short',
    day: '2-digit',
    year: 'numeric',
  });
}

export function daysElapsed(period: BudgetPeriod, now: Date = new Date()): number {
  if (period === 'Weekly') {
    const day = now.getDay();
    return day === 0 ? 7 : day;
  }
  if (period === 'Yearly') {
    const start = new Date(now.getFullYear(), 0, 0);
    const diff = now.getTime() - start.getTime();
    return Math.floor(diff / (1000 * 60 * 60 * 24));
  }
  return now.getDate();
}

export function getPeriodStartISO(
  period: BudgetPeriod,
  now: Date = new Date()
): string {
  if (period === 'Weekly') {
    const isoDay = now.getDay() === 0 ? 7 : now.getDay();
    const monday = new Date(
      now.getFullYear(),
      now.getMonth(),
      now.getDate() - (isoDay - 1)
    );
    return todayISO(monday);
  }
  if (period === 'Yearly') {
    return `${now.getFullYear()}-01-01`;
  }
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  return `${y}-${m}-01`;
}

export function calcXPForAmount(amount: number): number {
  return Math.max(5, Math.floor(amount / 10));
}

export function xpAtLevelStart(level: number): number {
  let sum = 0;
  for (let i = 1; i < level; i++) {
    sum += 100 * i;
  }
  return sum;
}

export function xpForNextLevel(level: number): number {
  return 100 * level;
}

export function getCurrentLevelXP(totalXP: number, level: number): number {
  return totalXP - xpAtLevelStart(level);
}

export function getRankTitle(level: number): string {
  return TITLES[Math.min(level, TITLES.length - 1)] || TITLES[1];
}

export function computeLevelFromXP(totalXP: number): number {
  const safeXP = Math.max(0, totalXP);
  let lvl = 1;
  while (safeXP - xpAtLevelStart(lvl) >= xpForNextLevel(lvl)) {
    lvl++;
  }
  return lvl;
}

export function getProratedBudget(
  budget: number,
  period: BudgetPeriod,
  now: Date = new Date()
): number {
  if (budget <= 0) return 0;
  const elapsed = Math.max(1, daysElapsed(period, now));
  return (budget / PERIOD_DAYS[period]) * elapsed;
}

export function getDailyAllowance(
  budget: number,
  spent: number,
  period: BudgetPeriod,
  now: Date = new Date()
): number {
  const daysLeft = PERIOD_DAYS[period] - daysElapsed(period, now);
  if (daysLeft <= 0) return 0;
  const remaining = budget - spent;
  return Math.max(remaining / daysLeft, 0);
}

export function createExpense(
  description: string,
  amount: number,
  category: ExpenseCategory,
  needWant: NeedWant,
  date: string = todayISO()
): Expense {
  return {
    id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    description,
    amount,
    category,
    date,
    needWant,
  };
}

export function getPeriodExpenses(
  expenses: Expense[],
  period: BudgetPeriod,
  now: Date = new Date()
): Expense[] {
  const start = getPeriodStartISO(period, now);
  return expenses.filter((e) => e.date >= start);
}

export interface DailySpendingPoint {
  date: string;
  label: string;
  total: number;
}

export function getDailySpendingLast30Days(
  expenses: Expense[],
  now: Date = new Date()
): DailySpendingPoint[] {
  const totalsByDate = new Map<string, number>();
  for (const e of expenses) {
    totalsByDate.set(e.date, (totalsByDate.get(e.date) ?? 0) + e.amount);
  }

  const points: DailySpendingPoint[] = [];
  for (let offset = 29; offset >= 0; offset--) {
    const day = new Date(
      now.getFullYear(),
      now.getMonth(),
      now.getDate() - offset
    );
    const iso = todayISO(day);
    const label = day.toLocaleDateString('en-US', {
      month: 'short',
      day: 'numeric',
    });
    points.push({
      date: iso,
      label,
      total: Number((totalsByDate.get(iso) ?? 0).toFixed(2)),
    });
  }
  return points;
}

export function applyUpdateExpense(
  state: AppState,
  id: string,
  description: string,
  amount: number,
  category: ExpenseCategory,
  needWant: NeedWant
): AppState {
  return {
    ...state,
    expenses: state.expenses.map((e) =>
      e.id === id ? { ...e, description, amount, category, needWant } : e
    ),
  };
}

export function applyDepositSavings(
  state: AppState,
  amount: number
): {
  nextState: AppState;
  xpEarned: number;
  leveledUp: boolean;
  newLevel: number;
} {
  const xpEarned = calcXPForAmount(amount);
  const updatedXP = state.totalXP + xpEarned;
  const updatedLevel = computeLevelFromXP(updatedXP);
  return {
    nextState: {
      ...state,
      currentSavings: state.currentSavings + amount,
      totalXP: updatedXP,
      level: updatedLevel,
    },
    xpEarned,
    leveledUp: updatedLevel > state.level,
    newLevel: updatedLevel,
  };
}

export function applyWithdrawSavings(
  state: AppState,
  amount: number
): {
  nextState: AppState;
  leveledDown: boolean;
  newLevel: number;
} {
  const actual = Math.min(amount, state.currentSavings);
  const penalty = Math.max(1, Math.floor(actual));
  const nextXP = Math.max(0, state.totalXP - penalty);
  const nextLevel = computeLevelFromXP(nextXP);
  return {
    nextState: {
      ...state,
      currentSavings: state.currentSavings - actual,
      totalXP: nextXP,
      level: nextLevel,
    },
    leveledDown: nextLevel < state.level,
    newLevel: nextLevel,
  };
}

export function applyClaimSavingsGoal(state: AppState, id: string): AppState {
  const targetGoal = state.savingsGoals.find((g) => g.id === id);
  if (
    !targetGoal ||
    targetGoal.achieved ||
    state.currentSavings < targetGoal.targetAmount
  ) {
    return state;
  }
  return {
    ...state,
    currentSavings: state.currentSavings - targetGoal.targetAmount,
    savingsGoals: state.savingsGoals.map((g) =>
      g.id === id ? { ...g, achieved: true } : g
    ),
  };
}

// ── Desktop v2/v3 compatible .dat save serializer & parser ──────────────────

const VALID_CATEGORIES = new Set<string>([
  'Food',
  'Transport',
  'School',
  'Entertainment',
  'Health',
  'Shopping',
  'Other',
]);

const VALID_THEMES = new Set<string>([
  'Dark',
  'Dark AMOLED',
  'Light',
  'Midnight Blue',
  'Forest Green',
  'Warm Sunset',
]);

export function serializeSaveFile(state: AppState): string {
  const lines: string[] = [
    `BUDGET=${state.monthlyBudget}`,
    `BUDGET_PERIOD=${state.budgetPeriod}`,
    `NEEDS_PERCENT=${state.needsPercent}`,
    `TRACKING_MODE=${state.trackingMode}`,
    `SAVINGS_GOAL=${state.savingsGoal}`,
    `CURRENT_SAVINGS=${state.currentSavings}`,
    `TOTAL_XP=${state.totalXP}`,
    `LEVEL=${state.level}`,
    `THEME=${state.theme}`,
    `EXPENSE_COUNT=${state.expenses.length}`,
  ];

  state.expenses.forEach((e, i) => {
    const safeDesc = e.description.replace(/\|/g, '\\|');
    lines.push(
      `EXPENSE_${i}=${e.date}|${e.category}|${safeDesc}|${e.amount}|${e.needWant}`
    );
  });

  lines.push(`GOAL_COUNT=${state.savingsGoals.length}`);
  state.savingsGoals.forEach((g, i) => {
    const safeName = g.name.replace(/\|/g, '\\|');
    lines.push(`GOAL_${i}=${safeName}|${g.targetAmount}|${g.achieved}`);
  });

  return lines.join('\n') + '\n';
}

function splitUnescapedPipes(value: string, maxParts: number): string[] {
  const parts: string[] = [];
  let current = '';
  for (let i = 0; i < value.length; i++) {
    const ch = value[i];
    if (ch === '\\' && value[i + 1] === '|') {
      current += '|';
      i++;
      continue;
    }
    if (ch === '|' && parts.length < maxParts - 1) {
      parts.push(current);
      current = '';
      continue;
    }
    current += ch;
  }
  parts.push(current);
  return parts;
}

export function parseSaveFile(content: string): AppState {
  const state: AppState = {
    ...DEFAULT_STATE,
    expenses: [],
    savingsGoals: [],
  };

  const lines = content.split(/\r?\n/);
  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line) continue;
    const eq = line.indexOf('=');
    if (eq === -1) continue;

    const key = line.slice(0, eq).trim();
    const value = line.slice(eq + 1).trim();

    switch (key) {
      case 'BUDGET': {
        const num = parseFloat(value);
        if (!Number.isNaN(num) && num >= 0) state.monthlyBudget = num;
        break;
      }
      case 'BUDGET_PERIOD':
        if (value === 'Weekly' || value === 'Monthly' || value === 'Yearly') {
          state.budgetPeriod = value;
        }
        break;
      case 'NEEDS_PERCENT': {
        const num = parseFloat(value);
        if (!Number.isNaN(num)) {
          state.needsPercent = Math.max(0, Math.min(100, num));
        }
        break;
      }
      case 'TRACKING_MODE':
        state.trackingMode = value === 'Advanced' ? 'Advanced' : 'Basic';
        break;
      case 'SAVINGS_GOAL': {
        const num = parseFloat(value);
        if (!Number.isNaN(num) && num > 0) state.savingsGoal = num;
        break;
      }
      case 'CURRENT_SAVINGS': {
        const num = parseFloat(value);
        if (!Number.isNaN(num) && num >= 0) state.currentSavings = num;
        break;
      }
      case 'TOTAL_XP': {
        const num = parseInt(value, 10);
        if (!Number.isNaN(num) && num >= 0) state.totalXP = num;
        break;
      }
      case 'LEVEL': {
        const num = parseInt(value, 10);
        if (!Number.isNaN(num) && num >= 1) state.level = num;
        break;
      }
      case 'THEME':
        if (VALID_THEMES.has(value)) state.theme = value as ThemeName;
        break;
      default:
        if (key.startsWith('EXPENSE_')) {
          const parts = splitUnescapedPipes(value, 5);
          if (parts.length >= 4) {
            const date = parts[0].trim();
            const rawCat = parts[1].trim();
            const category: ExpenseCategory = VALID_CATEGORIES.has(rawCat)
              ? (rawCat as ExpenseCategory)
              : 'Other';
            const description = parts[2].trim();
            const amount = parseFloat(parts[3].trim());
            const needWant: NeedWant =
              parts.length >= 5 && parts[4].trim() === 'Want' ? 'Want' : 'Need';
            if (
              /^\d{4}-\d{2}-\d{2}$/.test(date) &&
              description &&
              !Number.isNaN(amount) &&
              amount > 0
            ) {
              state.expenses.push(
                createExpense(description, amount, category, needWant, date)
              );
            }
          }
        } else if (key.startsWith('GOAL_')) {
          const parts = splitUnescapedPipes(value, 3);
          if (parts.length === 3) {
            const name = parts[0].trim();
            const targetAmount = parseFloat(parts[1].trim());
            const achieved = parts[2].trim().toLowerCase() === 'true';
            if (name && !Number.isNaN(targetAmount) && targetAmount > 0) {
              const goal: SavingsGoal = {
                id: `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
                name,
                targetAmount,
                achieved,
              };
              state.savingsGoals.push(goal);
            }
          }
        }
        break;
    }
  }

  return state;
}

export function loadState(): AppState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return DEFAULT_STATE;
    const parsed = JSON.parse(raw) as Partial<AppState>;
    return {
      budgetPeriod: parsed.budgetPeriod ?? DEFAULT_STATE.budgetPeriod,
      monthlyBudget:
        typeof parsed.monthlyBudget === 'number'
          ? parsed.monthlyBudget
          : DEFAULT_STATE.monthlyBudget,
      needsPercent:
        typeof parsed.needsPercent === 'number'
          ? parsed.needsPercent
          : DEFAULT_STATE.needsPercent,
      trackingMode: parsed.trackingMode ?? DEFAULT_STATE.trackingMode,
      expenses: Array.isArray(parsed.expenses)
        ? parsed.expenses.map((e) => ({
            ...e,
            needWant: e.needWant === 'Want' ? 'Want' : 'Need',
          }))
        : [],
      savingsGoal:
        typeof parsed.savingsGoal === 'number'
          ? parsed.savingsGoal
          : DEFAULT_STATE.savingsGoal,
      currentSavings:
        typeof parsed.currentSavings === 'number'
          ? parsed.currentSavings
          : DEFAULT_STATE.currentSavings,
      savingsGoals: Array.isArray(parsed.savingsGoals) ? parsed.savingsGoals : [],
      totalXP: typeof parsed.totalXP === 'number' ? parsed.totalXP : 0,
      level: typeof parsed.level === 'number' ? Math.max(1, parsed.level) : 1,
      theme: (parsed.theme as ThemeName) ?? DEFAULT_STATE.theme,
    };
  } catch {
    return DEFAULT_STATE;
  }
}

export function saveState(state: AppState): void {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch {
    // Ignore storage quota errors in ephemeral/private browsers
  }
}

export function formatPeso(amount: number): string {
  return `₱${amount.toFixed(2)}`;
}

export type StoreActions = {
  addExpense: (
    description: string,
    amount: number,
    category: ExpenseCategory,
    needWant: NeedWant
  ) => void;
  updateExpense: (
    id: string,
    description: string,
    amount: number,
    category: ExpenseCategory,
    needWant: NeedWant
  ) => void;
  removeExpense: (id: string) => void;
  clearExpenses: () => void;
  setBudgetConfig: (
    amount: number,
    period: BudgetPeriod,
    needsPercent?: number
  ) => void;
  setTrackingMode: (mode: TrackingMode) => void;
  setSavingsGoal: (goal: number) => void;
  depositSavings: (
    amount: number
  ) => { xpEarned: number; leveledUp: boolean; newLevel: number };
  withdrawSavings: (
    amount: number
  ) => { leveledDown: boolean; newLevel: number };
  addSavingsGoal: (name: string, targetAmount: number) => void;
  removeSavingsGoal: (id: string) => void;
  claimSavingsGoal: (id: string) => void;
  setTheme: (theme: ThemeName) => void;
  adminResetSavings: () => void;
  adminResetXP: () => void;
  adminResetBudget: () => void;
  adminFullReset: () => void;
};
