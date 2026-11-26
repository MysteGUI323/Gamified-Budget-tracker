import React, { useEffect, useMemo, useState } from 'react';
import {
  CATEGORIES,
  type BudgetPeriod,
  type Expense,
  type ExpenseCategory,
  type TrackingMode,
} from '../types';
import { CATEGORY_COLORS } from '../themes';
import {
  PERIOD_DAYS,
  daysElapsed,
  formatPeso,
  getDailyAllowance,
  getPeriodExpenses,
  getProratedBudget,
} from '../store';
import { ConfirmModal } from './ConfirmModal';

interface BudgetViewProps {
  expenses: Expense[];
  budget: number;
  budgetPeriod: BudgetPeriod;
  needsPercent: number;
  trackingMode: TrackingMode;
  onSetBudgetConfig: (
    amount: number,
    period: BudgetPeriod,
    needsPercent?: number
  ) => void;
  onSetTrackingMode: (mode: TrackingMode) => void;
}

const PERIOD_OPTIONS: BudgetPeriod[] = ['Weekly', 'Monthly', 'Yearly'];

function getBarColorClass(percent: number): string {
  if (percent >= 100) return 'bg-[var(--danger)]';
  if (percent >= 80) return 'bg-[var(--warning)]';
  return 'bg-[var(--success)]';
}

function getStatusInfo(
  percent: number,
  poolName: string
): { text: string; colorClass: string } {
  if (percent >= 100) {
    return {
      text: `⚠ Exceeded prorated ${poolName} budget.`,
      colorClass: 'text-[var(--danger)]',
    };
  }
  if (percent >= 80) {
    return {
      text: `⚡ Getting close to the ${poolName} prorated limit.`,
      colorClass: 'text-[var(--warning)]',
    };
  }
  return {
    text: `✅ On track with ${poolName} budget.`,
    colorClass: 'text-[var(--success)]',
  };
}

interface StatCardProps {
  title: string;
  value: string;
  colorClass: string;
}

const StatCard: React.FC<StatCardProps> = ({ title, value, colorClass }) => (
  <div className="flex flex-col items-center justify-center rounded border border-[var(--border)] bg-[var(--bg)] px-2 py-2.5 text-center">
    <span className={`text-[11px] font-medium ${colorClass}`}>{title}</span>
    <span className={`mt-0.5 text-sm font-bold ${colorClass}`}>{value}</span>
  </div>
);

interface DonutChartProps {
  expenses: Expense[];
}

const SpendingDonutChart: React.FC<DonutChartProps> = ({ expenses }) => {
  const [hoveredCategory, setHoveredCategory] =
    useState<ExpenseCategory | null>(null);

  const { slices, total } = useMemo(() => {
    const totals = CATEGORIES.map((cat) => ({
      category: cat,
      value: expenses
        .filter((e) => e.category === cat)
        .reduce((sum, e) => sum + e.amount, 0),
      color: CATEGORY_COLORS[cat],
    }));
    const sum = totals.reduce((acc, item) => acc + item.value, 0);
    return { slices: totals, total: sum };
  }, [expenses]);

  const activeSlice = hoveredCategory
    ? slices.find((s) => s.category === hoveredCategory && s.value > 0)
    : undefined;

  const radius = 64;
  const strokeWidth = 34;
  const circumference = 2 * Math.PI * radius;

  let cumulativePercent = 0;

  return (
    <div className="flex flex-col rounded-xl border border-[var(--border)] bg-[var(--card)] p-4">
      <h3 className="text-center text-[15px] font-bold text-[var(--text-primary)]">
        Spending Breakdown
      </h3>

      <div className="my-3 flex items-center justify-center">
        <svg viewBox="0 0 180 180" className="h-44 w-44">
          {total <= 0 ? (
            <>
              <circle
                cx="90"
                cy="90"
                r={radius}
                fill="none"
                stroke="var(--border)"
                strokeWidth={strokeWidth}
              />
              <text
                x="90"
                y="94"
                textAnchor="middle"
                fill="var(--text-secondary)"
                fontSize="11"
              >
                No expenses yet
              </text>
            </>
          ) : (
            <>
              {slices.map((slice) => {
                if (slice.value <= 0) return null;
                const fraction = slice.value / total;
                const dashArray = `${fraction * circumference} ${circumference}`;
                const dashOffset = -cumulativePercent * circumference;
                cumulativePercent += fraction;
                const isHovered = hoveredCategory === slice.category;
                return (
                  <circle
                    key={slice.category}
                    cx="90"
                    cy="90"
                    r={radius}
                    fill="none"
                    stroke={slice.color}
                    strokeWidth={isHovered ? strokeWidth + 5 : strokeWidth}
                    strokeDasharray={dashArray}
                    strokeDashoffset={dashOffset}
                    transform="rotate(-90 90 90)"
                    opacity={hoveredCategory && !isHovered ? 0.55 : 1}
                    className="cursor-pointer transition-all duration-150"
                    onMouseEnter={() => setHoveredCategory(slice.category)}
                    onMouseLeave={() => setHoveredCategory(null)}
                  />
                );
              })}
              {activeSlice ? (
                <>
                  <text
                    x="90"
                    y="84"
                    textAnchor="middle"
                    fill="var(--text-secondary)"
                    fontSize="10"
                    fontWeight="bold"
                  >
                    {activeSlice.category}
                  </text>
                  <text
                    x="90"
                    y="99"
                    textAnchor="middle"
                    fill="var(--text-primary)"
                    fontSize="12"
                    fontWeight="bold"
                  >
                    {formatPeso(activeSlice.value)}
                  </text>
                </>
              ) : (
                <text
                  x="90"
                  y="94"
                  textAnchor="middle"
                  fill="var(--text-primary)"
                  fontSize="14"
                  fontWeight="bold"
                >
                  ₱{Math.round(total)}
                </text>
              )}
            </>
          )}
        </svg>
      </div>

      {total > 0 && (
        <div className="grid grid-cols-2 gap-x-2 gap-y-1.5 text-[11px] text-[var(--text-secondary)]">
          {slices.map((slice) => {
            if (slice.value <= 0) return null;
            const pct = Math.round((slice.value / total) * 100);
            const isHovered = hoveredCategory === slice.category;
            return (
              <div
                key={slice.category}
                onMouseEnter={() => setHoveredCategory(slice.category)}
                onMouseLeave={() => setHoveredCategory(null)}
                className={`flex cursor-pointer items-center gap-1.5 rounded px-1 py-0.5 transition ${
                  isHovered
                    ? 'bg-[var(--input)] text-[var(--text-primary)]'
                    : ''
                }`}
              >
                <span
                  className="inline-block h-2.5 w-2.5 shrink-0 rounded-sm"
                  style={{ backgroundColor: slice.color }}
                />
                <span className="truncate">
                  {slice.category} {pct}%
                </span>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

export const BudgetView: React.FC<BudgetViewProps> = ({
  expenses,
  budget,
  budgetPeriod,
  needsPercent,
  trackingMode,
  onSetBudgetConfig,
  onSetTrackingMode,
}) => {
  const [selectedPeriod, setSelectedPeriod] =
    useState<BudgetPeriod>(budgetPeriod);
  const [budgetInput, setBudgetInput] = useState(budget.toFixed(2));
  const [needsInput, setNeedsInput] = useState(String(Math.round(needsPercent)));
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    setSelectedPeriod(budgetPeriod);
    setBudgetInput(budget.toFixed(2));
    setNeedsInput(String(Math.round(needsPercent)));
  }, [budget, budgetPeriod, needsPercent]);

  const isAdvanced = trackingMode === 'Advanced';
  const wantsPercent = 100 - needsPercent;

  const periodExpenses = useMemo(
    () => getPeriodExpenses(expenses, budgetPeriod),
    [expenses, budgetPeriod]
  );

  const spentThisPeriod = useMemo(
    () => periodExpenses.reduce((sum, e) => sum + e.amount, 0),
    [periodExpenses]
  );

  const needsSpentThisPeriod = useMemo(
    () =>
      periodExpenses
        .filter((e) => e.needWant === 'Need')
        .reduce((sum, e) => sum + e.amount, 0),
    [periodExpenses]
  );

  const wantsSpentThisPeriod = useMemo(
    () =>
      periodExpenses
        .filter((e) => e.needWant === 'Want')
        .reduce((sum, e) => sum + e.amount, 0),
    [periodExpenses]
  );

  const elapsed = daysElapsed(budgetPeriod);
  const totalDays = PERIOD_DAYS[budgetPeriod];
  const dailyRate = totalDays > 0 ? budget / totalDays : 0;

  const prorated = getProratedBudget(budget, budgetPeriod);
  const remainingProrated = prorated - spentThisPeriod;
  const dailyAllowance = getDailyAllowance(budget, spentThisPeriod, budgetPeriod);
  const basicPct =
    prorated > 0 ? Math.floor((spentThisPeriod / prorated) * 100) : 0;
  const basicWidth = Math.min(basicPct, 100);

  // Needs & Wants pools
  const needsBudget = budget * (needsPercent / 100);
  const wantsBudget = budget * (wantsPercent / 100);

  const needsProrated = getProratedBudget(needsBudget, budgetPeriod);
  const needsRemaining = needsProrated - needsSpentThisPeriod;
  const needsDailyAllowance = getDailyAllowance(
    needsBudget,
    needsSpentThisPeriod,
    budgetPeriod
  );
  const needsPct =
    needsProrated > 0 ? Math.floor((needsSpentThisPeriod / needsProrated) * 100) : 0;
  const needsWidth = Math.min(needsPct, 100);

  const wantsProrated = getProratedBudget(wantsBudget, budgetPeriod);
  const wantsRemaining = wantsProrated - wantsSpentThisPeriod;
  const wantsDailyAllowance = getDailyAllowance(
    wantsBudget,
    wantsSpentThisPeriod,
    budgetPeriod
  );
  const wantsPct =
    wantsProrated > 0 ? Math.floor((wantsSpentThisPeriod / wantsProrated) * 100) : 0;
  const wantsWidth = Math.min(wantsPct, 100);

  const hintElapsed = daysElapsed(selectedPeriod);
  const hintTotalDays = PERIOD_DAYS[selectedPeriod];

  const handleApplyBudget = (e: React.FormEvent) => {
    e.preventDefault();
    const parsedBudget = parseFloat(budgetInput.trim());
    if (Number.isNaN(parsedBudget) || parsedBudget <= 0) {
      setErrorMsg(
        isAdvanced
          ? 'Enter a valid budget amount and needs % (0-100).'
          : 'Enter a valid budget amount.'
      );
      return;
    }

    if (isAdvanced) {
      const parsedNeeds = parseFloat(needsInput.trim());
      if (Number.isNaN(parsedNeeds) || parsedNeeds < 0 || parsedNeeds > 100) {
        setErrorMsg('Enter a valid budget amount and needs % (0-100).');
        return;
      }
      onSetBudgetConfig(parsedBudget, selectedPeriod, parsedNeeds);
    } else {
      onSetBudgetConfig(parsedBudget, selectedPeriod);
    }
  };

  const basicStatus = getStatusInfo(basicPct, budgetPeriod.toLowerCase());
  const advTotalStatus = getStatusInfo(
    basicPct,
    `total ${budgetPeriod.toLowerCase()}`
  );
  const needsStatus = getStatusInfo(needsPct, 'needs');
  const wantsStatus = getStatusInfo(wantsPct, 'wants');

  return (
    <div className="flex flex-col gap-3">
      {/* Budget Settings Card */}
      <form
        onSubmit={handleApplyBudget}
        className="rounded-lg border border-[var(--accent)] bg-[var(--card)] p-4"
      >
        <h2 className="mb-3 text-[15px] font-bold text-[var(--accent)]">
          💰 Budget Settings
        </h2>

        <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
          <div className="flex items-center gap-2.5">
            <label
              htmlFor="budget-period"
              className="w-32 shrink-0 text-[13px] text-[var(--text-secondary)]"
            >
              Budget Period:
            </label>
            <select
              id="budget-period"
              value={selectedPeriod}
              onChange={(e) => setSelectedPeriod(e.target.value as BudgetPeriod)}
              className="flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] focus:border-[var(--accent)] focus:outline-none"
            >
              {PERIOD_OPTIONS.map((p) => (
                <option key={p} value={p}>
                  {p}
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-center gap-2">
            <label
              htmlFor="budget-amount"
              className="shrink-0 text-[13px] text-[var(--text-secondary)]"
            >
              Budget Amount (₱):
            </label>
            <input
              id="budget-amount"
              type="number"
              step="0.01"
              min="0.01"
              value={budgetInput}
              onChange={(e) => setBudgetInput(e.target.value)}
              placeholder="0.00"
              className="min-w-0 flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] focus:border-[var(--accent)] focus:outline-none"
            />
            <button
              type="submit"
              className="cursor-pointer shrink-0 rounded-lg bg-[var(--accent)] px-4 py-1.5 text-[13px] font-bold text-white transition hover:brightness-110"
            >
              Set Budget
            </button>
          </div>

          {isAdvanced && (
            <div className="flex items-center gap-2.5">
              <label
                htmlFor="needs-percent"
                className="shrink-0 whitespace-nowrap text-[13px] text-[var(--text-secondary)]"
              >
                Needs % (rest = Wants):
              </label>
              <input
                id="needs-percent"
                type="number"
                min="0"
                max="100"
                value={needsInput}
                onChange={(e) => setNeedsInput(e.target.value)}
                placeholder="50"
                className="flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] focus:border-[var(--accent)] focus:outline-none"
              />
            </div>
          )}
        </div>

        <p className="mt-2.5 text-[11px] text-[var(--text-secondary)]">
          Day {hintElapsed} of {hintTotalDays} in current{' '}
          {selectedPeriod.toLowerCase()} — budget resets to 0 on period change
        </p>
      </form>

      {/* Main Split: LEFT Donut Chart + Mode Toggle | RIGHT Stats */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-[280px_1fr]">
        {/* Left Column */}
        <div className="flex flex-col justify-between gap-2.5">
          <SpendingDonutChart expenses={expenses} />

          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              aria-pressed={!isAdvanced}
              onClick={() => onSetTrackingMode('Basic')}
              className={`cursor-pointer rounded-lg px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110 ${
                !isAdvanced ? 'bg-[var(--accent)]' : 'bg-[var(--border)]'
              }`}
            >
              Basic
            </button>
            <button
              type="button"
              aria-pressed={isAdvanced}
              onClick={() => onSetTrackingMode('Advanced')}
              className={`cursor-pointer rounded-lg px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110 ${
                isAdvanced ? 'bg-[var(--accent)]' : 'bg-[var(--border)]'
              }`}
            >
              Advanced
            </button>
          </div>
        </div>

        {/* Right Column */}
        <div className="flex flex-col gap-3">
          <div className="py-1 text-center">
            <p className="text-[15px] font-bold text-[var(--text-primary)]">
              {isAdvanced
                ? `${budgetPeriod} Budget: ${formatPeso(budget)} (Day ${elapsed} of ${totalDays}) — Needs: ${Math.round(needsPercent)}% / Wants: ${Math.round(wantsPercent)}%`
                : `${budgetPeriod} Budget: ${formatPeso(budget)} (Day ${elapsed} of ${totalDays})`}
            </p>
            <p className="mt-1 text-[11px] text-[var(--text-secondary)]">
              Daily rate: {formatPeso(dailyRate)} • Prorated budget for today:{' '}
              {formatPeso(prorated)}
            </p>
          </div>

          {!isAdvanced ? (
            <div className="flex flex-col gap-3">
              {/* Basic Progress Bar */}
              <div className="flex flex-col gap-1">
                <div className="relative h-7 w-full overflow-hidden rounded border border-[var(--border)] bg-[var(--card)]">
                  <div
                    className={`h-full transition-all duration-300 ${getBarColorClass(basicPct)}`}
                    style={{ width: `${basicWidth}%` }}
                  />
                  <span className="absolute inset-0 flex items-center justify-center text-xs font-bold text-[var(--text-primary)] drop-shadow-[0_1px_1px_rgba(0,0,0,0.45)]">
                    {basicPct}% of prorated budget used
                  </span>
                </div>
                <p
                  className={`text-center text-[13px] font-medium ${basicStatus.colorClass}`}
                >
                  {basicStatus.text}
                </p>
              </div>

              {/* Basic 4 Stat Cards */}
              <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                <StatCard
                  title="Should've Spent"
                  value={formatPeso(prorated)}
                  colorClass="text-[var(--accent)]"
                />
                <StatCard
                  title="Actually Spent"
                  value={formatPeso(spentThisPeriod)}
                  colorClass="text-[var(--danger)]"
                />
                <StatCard
                  title="Today's Buffer"
                  value={formatPeso(Math.max(remainingProrated, 0))}
                  colorClass="text-[var(--success)]"
                />
                <StatCard
                  title="Safe to Spend"
                  value={formatPeso(dailyAllowance)}
                  colorClass="text-[var(--warning)]"
                />
              </div>
            </div>
          ) : (
            <div className="flex flex-col gap-3">
              {/* Advanced Total Progress Bar */}
              <div className="flex flex-col gap-1">
                <div className="relative h-7 w-full overflow-hidden rounded border border-[var(--border)] bg-[var(--card)]">
                  <div
                    className={`h-full transition-all duration-300 ${getBarColorClass(basicPct)}`}
                    style={{ width: `${basicWidth}%` }}
                  />
                  <span className="absolute inset-0 flex items-center justify-center text-xs font-bold text-[var(--text-primary)] drop-shadow-[0_1px_1px_rgba(0,0,0,0.45)]">
                    {basicPct}% of total prorated budget used
                  </span>
                </div>
                <p
                  className={`text-center text-[11px] font-medium ${advTotalStatus.colorClass}`}
                >
                  {advTotalStatus.text}
                </p>
              </div>

              {/* Needs & Wants Split Pool Cards */}
              <div className="grid grid-cols-1 gap-3 xl:grid-cols-2">
                {/* NEEDS Card */}
                <div className="flex flex-col justify-between gap-2.5 rounded-lg border border-[var(--accent)] bg-[var(--card)] p-3.5">
                  <div>
                    <h3 className="text-[13px] font-bold text-[var(--accent)]">
                      🏠 NEEDS
                    </h3>
                    <p className="text-[11px] text-[var(--text-secondary)]">
                      Expenses tagged as Need
                    </p>
                  </div>

                  <div className="flex flex-col gap-1">
                    <div className="relative h-6 w-full overflow-hidden rounded border border-[var(--border)] bg-[var(--bg)]">
                      <div
                        className={`h-full transition-all duration-300 ${getBarColorClass(needsPct)}`}
                        style={{ width: `${needsWidth}%` }}
                      />
                      <span className="absolute inset-0 flex items-center justify-center text-[11px] font-bold text-[var(--text-primary)] drop-shadow-[0_1px_1px_rgba(0,0,0,0.45)]">
                        {needsPct}% of needs prorated budget used
                      </span>
                    </div>
                    <p className={`text-[11px] ${needsStatus.colorClass}`}>
                      {needsStatus.text}
                    </p>
                  </div>

                  <div className="grid grid-cols-2 gap-1.5 sm:grid-cols-4">
                    <StatCard
                      title="Should've Spent"
                      value={formatPeso(needsProrated)}
                      colorClass="text-[var(--accent)]"
                    />
                    <StatCard
                      title="Actually Spent"
                      value={formatPeso(needsSpentThisPeriod)}
                      colorClass="text-[var(--danger)]"
                    />
                    <StatCard
                      title="Today's Buffer"
                      value={formatPeso(Math.max(needsRemaining, 0))}
                      colorClass="text-[var(--success)]"
                    />
                    <StatCard
                      title="Safe to Spend"
                      value={formatPeso(needsDailyAllowance)}
                      colorClass="text-[var(--warning)]"
                    />
                  </div>
                </div>

                {/* WANTS Card */}
                <div className="flex flex-col justify-between gap-2.5 rounded-lg border border-[var(--warning)] bg-[var(--card)] p-3.5">
                  <div>
                    <h3 className="text-[13px] font-bold text-[var(--warning)]">
                      🎉 WANTS
                    </h3>
                    <p className="text-[11px] text-[var(--text-secondary)]">
                      Expenses tagged as Want
                    </p>
                  </div>

                  <div className="flex flex-col gap-1">
                    <div className="relative h-6 w-full overflow-hidden rounded border border-[var(--border)] bg-[var(--bg)]">
                      <div
                        className={`h-full transition-all duration-300 ${getBarColorClass(wantsPct)}`}
                        style={{ width: `${wantsWidth}%` }}
                      />
                      <span className="absolute inset-0 flex items-center justify-center text-[11px] font-bold text-[var(--text-primary)] drop-shadow-[0_1px_1px_rgba(0,0,0,0.45)]">
                        {wantsPct}% of wants prorated budget used
                      </span>
                    </div>
                    <p className={`text-[11px] ${wantsStatus.colorClass}`}>
                      {wantsStatus.text}
                    </p>
                  </div>

                  <div className="grid grid-cols-2 gap-1.5 sm:grid-cols-4">
                    <StatCard
                      title="Should've Spent"
                      value={formatPeso(wantsProrated)}
                      colorClass="text-[var(--accent)]"
                    />
                    <StatCard
                      title="Actually Spent"
                      value={formatPeso(wantsSpentThisPeriod)}
                      colorClass="text-[var(--danger)]"
                    />
                    <StatCard
                      title="Today's Buffer"
                      value={formatPeso(Math.max(wantsRemaining, 0))}
                      colorClass="text-[var(--success)]"
                    />
                    <StatCard
                      title="Safe to Spend"
                      value={formatPeso(wantsDailyAllowance)}
                      colorClass="text-[var(--warning)]"
                    />
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>

      <ConfirmModal
        open={errorMsg !== null}
        title="Oops"
        message={errorMsg ?? ''}
        infoOnly
        onConfirm={() => setErrorMsg(null)}
        onCancel={() => setErrorMsg(null)}
      />
    </div>
  );
};
