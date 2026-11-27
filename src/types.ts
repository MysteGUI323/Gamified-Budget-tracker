export const CATEGORIES = [
  'Food',
  'Transport',
  'School',
  'Entertainment',
  'Health',
  'Shopping',
  'Other',
] as const;

export type ExpenseCategory = (typeof CATEGORIES)[number];

export type NeedWant = 'Need' | 'Want';

export type BudgetPeriod = 'Weekly' | 'Monthly' | 'Yearly';

export type TrackingMode = 'Basic' | 'Advanced';

export type ThemeName =
  | 'Dark'
  | 'Dark AMOLED'
  | 'Light'
  | 'Midnight Blue'
  | 'Forest Green'
  | 'Warm Sunset';

export type NavTab =
  | 'EXPENSES'
  | 'BUDGET'
  | 'SAVINGS'
  | 'HISTORY'
  | 'ADVISOR'
  | 'SETTINGS';

export interface GroundingSource {
  title: string;
  uri: string;
}

export interface ChatMessage {
  id: string;
  role: 'user' | 'assistant';
  text: string;
  timestamp: string;
  sources?: GroundingSource[];
  modelUsed?: string;
  searchUsed?: boolean;
}

export interface Expense {
  id: string;
  description: string;
  amount: number;
  category: ExpenseCategory;
  date: string; // YYYY-MM-DD
  needWant: NeedWant;
}

export interface SavingsGoal {
  id: string;
  name: string;
  targetAmount: number;
  achieved: boolean;
}

export interface AppState {
  budgetPeriod: BudgetPeriod;
  monthlyBudget: number;
  needsPercent: number;
  trackingMode: TrackingMode;
  expenses: Expense[];
  savingsGoal: number;
  currentSavings: number;
  savingsGoals: SavingsGoal[];
  totalXP: number;
  level: number;
  theme: ThemeName;
}
