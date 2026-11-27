import test from 'node:test';
import assert from 'node:assert/strict';
import {
  DEFAULT_STATE,
  applyClaimSavingsGoal,
  applyDepositSavings,
  applyUpdateExpense,
  applyWithdrawSavings,
  calcXPForAmount,
  computeLevelFromXP,
  createExpense,
  daysElapsed,
  getCurrentLevelXP,
  getDailyAllowance,
  getDailySpendingLast30Days,
  getPeriodExpenses,
  getPeriodStartISO,
  getProratedBudget,
  getRankTitle,
  parseSaveFile,
  serializeSaveFile,
  xpForNextLevel,
} from './store';
import type { AppState } from './types';

test('prorated budget and daily allowance calculations', () => {
  // Nov 26, 2026 (Thursday -> ISO day 4)
  const sampleDate = new Date(2026, 10, 26);

  assert.equal(daysElapsed('Weekly', sampleDate), 4);
  assert.equal(daysElapsed('Monthly', sampleDate), 26);

  // Weekly budget 700, 4 days elapsed -> prorated 400
  assert.equal(getProratedBudget(700, 'Weekly', sampleDate), 400);
  // 3 days left, spent 250 -> remaining 450 / 3 = 150
  assert.equal(getDailyAllowance(700, 250, 'Weekly', sampleDate), 150);
  // Overspent -> floors at 0
  assert.equal(getDailyAllowance(700, 900, 'Weekly', sampleDate), 0);
  // Zero budget -> prorated 0
  assert.equal(getProratedBudget(0, 'Monthly', sampleDate), 0);
});

test('period filtering includes only expenses within current period', () => {
  const sampleDate = new Date(2026, 10, 26); // Thu Nov 26, 2026 (Mon is Nov 23)
  assert.equal(getPeriodStartISO('Weekly', sampleDate), '2026-11-23');
  assert.equal(getPeriodStartISO('Monthly', sampleDate), '2026-11-01');
  assert.equal(getPeriodStartISO('Yearly', sampleDate), '2026-01-01');

  const expenses = [
    createExpense('Old lunch', 100, 'Food', 'Need', '2026-10-31'),
    createExpense('Monday bus', 50, 'Transport', 'Need', '2026-11-23'),
    createExpense('Coffee', 120, 'Food', 'Want', '2026-11-26'),
  ];

  const monthly = getPeriodExpenses(expenses, 'Monthly', sampleDate);
  assert.equal(monthly.length, 2);

  const weekly = getPeriodExpenses(expenses, 'Weekly', sampleDate);
  assert.equal(weekly.length, 2);
});

test('XP calculation, level-up, level-down, and rank titles', () => {
  assert.equal(calcXPForAmount(10), 5); // min +5 XP
  assert.equal(calcXPForAmount(500), 50);
  assert.equal(calcXPForAmount(1250), 125);

  assert.equal(computeLevelFromXP(0), 1);
  assert.equal(computeLevelFromXP(99), 1);
  assert.equal(computeLevelFromXP(100), 2);
  assert.equal(computeLevelFromXP(299), 2);
  assert.equal(computeLevelFromXP(300), 3);

  assert.equal(getCurrentLevelXP(150, 2), 50);
  assert.equal(xpForNextLevel(2), 200);
  assert.equal(getRankTitle(1), 'Broke Boy');
  assert.equal(getRankTitle(10), 'Financial Legend');
  assert.equal(getRankTitle(99), 'Financial Legend');

  // Deposit ₱1000 -> +100 XP -> Level 2
  const deposit = applyDepositSavings(DEFAULT_STATE, 1000);
  assert.equal(deposit.xpEarned, 100);
  assert.equal(deposit.leveledUp, true);
  assert.equal(deposit.newLevel, 2);
  assert.equal(deposit.nextState.currentSavings, 1000);

  // Withdraw ₱20 -> -20 XP -> 80 XP -> Level down back to 1
  const withdraw = applyWithdrawSavings(deposit.nextState, 20);
  assert.equal(withdraw.leveledDown, true);
  assert.equal(withdraw.newLevel, 1);
  assert.equal(withdraw.nextState.currentSavings, 980);
  assert.equal(withdraw.nextState.totalXP, 80);
});

test('goal claiming and expense updating transitions', () => {
  const expense = createExpense('Old title', 100, 'Other', 'Want', '2026-11-26');
  const stateWithExpense: AppState = {
    ...DEFAULT_STATE,
    currentSavings: 600,
    expenses: [expense],
    savingsGoals: [
      { id: 'g1', name: 'Calculator', targetAmount: 500, achieved: false },
      { id: 'g2', name: 'Laptop', targetAmount: 2000, achieved: false },
    ],
  };

  const updated = applyUpdateExpense(
    stateWithExpense,
    expense.id,
    'Scientific Calc',
    250,
    'School',
    'Need'
  );
  assert.equal(updated.expenses[0].description, 'Scientific Calc');
  assert.equal(updated.expenses[0].amount, 250);
  assert.equal(updated.expenses[0].category, 'School');
  assert.equal(updated.expenses[0].needWant, 'Need');

  const claimed = applyClaimSavingsGoal(updated, 'g1');
  assert.equal(claimed.currentSavings, 100);
  assert.equal(claimed.savingsGoals[0].achieved, true);

  // Insufficient funds for g2 -> unchanged
  const cannotClaim = applyClaimSavingsGoal(claimed, 'g2');
  assert.equal(cannotClaim.currentSavings, 100);
  assert.equal(cannotClaim.savingsGoals[1].achieved, false);
});

test('Desktop v2/v3 .dat save serialization and backward-compatible parsing', () => {
  const sample: AppState = {
    ...DEFAULT_STATE,
    budgetPeriod: 'Weekly',
    monthlyBudget: 1500,
    needsPercent: 60,
    trackingMode: 'Advanced',
    savingsGoal: 2500,
    currentSavings: 800,
    totalXP: 120,
    level: 2,
    theme: 'Midnight Blue',
    expenses: [
      createExpense('Coffee | Cake', 185.5, 'Food', 'Want', '2026-11-25'),
    ],
    savingsGoals: [{ id: 'g1', name: 'Books | Bag', targetAmount: 700, achieved: false }],
  };

  const serialized = serializeSaveFile(sample);
  const restored = parseSaveFile(serialized);

  assert.equal(restored.budgetPeriod, 'Weekly');
  assert.equal(restored.monthlyBudget, 1500);
  assert.equal(restored.needsPercent, 60);
  assert.equal(restored.trackingMode, 'Advanced');
  assert.equal(restored.theme, 'Midnight Blue');
  assert.equal(restored.expenses.length, 1);
  assert.equal(restored.expenses[0].description, 'Coffee | Cake');
  assert.equal(restored.expenses[0].needWant, 'Want');
  assert.equal(restored.savingsGoals[0].name, 'Books | Bag');

  // v2.0 4-field format defaults needWant to "Need"
  const legacyV2 = `BUDGET=3000\nTHEME=Dark AMOLED\nEXPENSE_0=2026-11-20|School|Notebook|75.0\n`;
  const parsedV2 = parseSaveFile(legacyV2);
  assert.equal(parsedV2.monthlyBudget, 3000);
  assert.equal(parsedV2.theme, 'Dark AMOLED');
  assert.equal(parsedV2.expenses.length, 1);
  assert.equal(parsedV2.expenses[0].needWant, 'Need');
});

test('daily spending over last 30 days aggregates by date and excludes older entries', () => {
  const now = new Date(2026, 10, 26); // 2026-11-26; 29 days prior is 2026-10-28
  const expenses = [
    createExpense('Too old', 999, 'Other', 'Want', '2026-10-27'),
    createExpense('Boundary day', 120, 'Food', 'Need', '2026-10-28'),
    createExpense('Morning coffee', 80, 'Food', 'Want', '2026-11-26'),
    createExpense('Dinner', 220.5, 'Food', 'Need', '2026-11-26'),
  ];

  const series = getDailySpendingLast30Days(expenses, now);
  assert.equal(series.length, 30);
  assert.equal(series[0].date, '2026-10-28');
  assert.equal(series[0].total, 120);
  assert.equal(series[1].total, 0);
  assert.equal(series[29].date, '2026-11-26');
  assert.equal(series[29].total, 300.5);
});
