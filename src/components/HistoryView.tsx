import React, { useMemo, useState } from 'react';
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { CATEGORIES, type Expense } from '../types';
import { CATEGORY_COLORS, CATEGORY_ICONS } from '../themes';
import {
  formatExpenseDate,
  formatPeso,
  getDailySpendingLast30Days,
} from '../store';
import { ConfirmModal } from './ConfirmModal';

interface HistoryViewProps {
  expenses: Expense[];
  onClearAll: () => void;
}

type SortKey = 'date' | 'needWant' | 'category' | 'description' | 'amount';
type SortDir = 'asc' | 'desc';

export const HistoryView: React.FC<HistoryViewProps> = ({
  expenses,
  onClearAll,
}) => {
  const [confirmClear, setConfirmClear] = useState(false);
  const [sortKey, setSortKey] = useState<SortKey>('date');
  const [sortDir, setSortDir] = useState<SortDir>('desc');

  const handleSort = (key: SortKey) => {
    if (sortKey === key) {
      setSortDir((d) => (d === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortKey(key);
      setSortDir(key === 'date' || key === 'amount' ? 'desc' : 'asc');
    }
  };

  const sortedExpenses = useMemo(() => {
    const copy = [...expenses];
    copy.sort((a, b) => {
      let cmp = 0;
      if (sortKey === 'amount') {
        cmp = a.amount - b.amount;
      } else {
        cmp = a[sortKey].localeCompare(b[sortKey]);
      }
      return sortDir === 'asc' ? cmp : -cmp;
    });
    return copy;
  }, [expenses, sortKey, sortDir]);

  const grandTotal = useMemo(
    () => expenses.reduce((sum, e) => sum + e.amount, 0),
    [expenses]
  );

  const categoryTotals = useMemo(
    () =>
      CATEGORIES.map((cat) => {
        const total = expenses
          .filter((e) => e.category === cat)
          .reduce((sum, e) => sum + e.amount, 0);
        return { category: cat, total };
      }).filter((item) => item.total > 0),
    [expenses]
  );

  const dailySpendingData = useMemo(
    () => getDailySpendingLast30Days(expenses),
    [expenses]
  );

  const last30DaysTotal = useMemo(
    () => dailySpendingData.reduce((sum, d) => sum + d.total, 0),
    [dailySpendingData]
  );

  const renderSortIndicator = (key: SortKey) => {
    if (sortKey !== key) return '';
    return sortDir === 'asc' ? ' ↑' : ' ↓';
  };

  return (
    <div className="flex flex-col gap-3">
      {/* Header Bar */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-[15px] font-bold text-[var(--text-primary)]">
          📊 Expense History &amp; Summary
        </h2>
        <button
          type="button"
          onClick={() => setConfirmClear(true)}
          className="cursor-pointer rounded-lg bg-[var(--danger)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
        >
          🗑 Clear All History
        </button>
      </div>

      {/* Daily Total Spending Line Chart (Last 30 Days) */}
      <section
        data-testid="daily-spending-chart"
        className="rounded-lg border border-[var(--border)] bg-[var(--card)] p-4"
      >
        <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-[14px] font-bold text-[var(--accent)]">
            📈 Daily Spending (Last 30 Days)
          </h3>
          <span className="text-xs font-semibold text-[var(--text-secondary)]">
            30-Day Total: {formatPeso(last30DaysTotal)}
          </span>
        </div>

        <div className="h-52 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <LineChart
              data={dailySpendingData}
              margin={{ top: 8, right: 16, left: 4, bottom: 0 }}
            >
              <CartesianGrid
                stroke="var(--border)"
                strokeDasharray="3 3"
                vertical={false}
              />
              <XAxis
                dataKey="label"
                tick={{ fill: 'var(--text-secondary)', fontSize: 11 }}
                tickLine={false}
                axisLine={{ stroke: 'var(--border)' }}
                interval={4}
              />
              <YAxis
                tick={{ fill: 'var(--text-secondary)', fontSize: 11 }}
                tickLine={false}
                axisLine={false}
                tickFormatter={(val: number) => `₱${val}`}
                width={56}
              />
              <Tooltip
                contentStyle={{
                  backgroundColor: 'var(--card)',
                  borderColor: 'var(--accent)',
                  borderRadius: '8px',
                  color: 'var(--text-primary)',
                  fontSize: '12px',
                }}
                labelStyle={{
                  color: 'var(--text-secondary)',
                  fontWeight: 600,
                }}
                formatter={(value) => [
                  formatPeso(Number(value ?? 0)),
                  'Spent',
                ]}
              />
              <Line
                type="monotone"
                dataKey="total"
                stroke="var(--accent)"
                strokeWidth={2.5}
                dot={{ r: 2.5, fill: 'var(--accent)', strokeWidth: 0 }}
                activeDot={{
                  r: 5,
                  fill: 'var(--warning)',
                  stroke: 'var(--card)',
                  strokeWidth: 2,
                }}
              />
            </LineChart>
          </ResponsiveContainer>
        </div>
      </section>

      {/* Split Panel: LEFT Table | RIGHT Category Breakdown */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-[1.45fr_1fr]">
        {/* Expense Table */}
        <div className="flex flex-col gap-2">
          <div className="min-h-[320px] max-h-[420px] overflow-auto rounded border border-[var(--border)] bg-[var(--card)]">
            <table className="w-full border-collapse text-left text-[13px]">
              <thead className="sticky top-0 bg-[var(--accent)] text-slate-950">
                <tr>
                  <th className="px-3 py-2 font-bold">
                    <button
                      type="button"
                      onClick={() => handleSort('date')}
                      className="cursor-pointer font-bold hover:underline"
                    >
                      Date{renderSortIndicator('date')}
                    </button>
                  </th>
                  <th className="px-3 py-2 font-bold">
                    <button
                      type="button"
                      onClick={() => handleSort('needWant')}
                      className="cursor-pointer font-bold hover:underline"
                    >
                      Type{renderSortIndicator('needWant')}
                    </button>
                  </th>
                  <th className="px-3 py-2 font-bold">
                    <button
                      type="button"
                      onClick={() => handleSort('category')}
                      className="cursor-pointer font-bold hover:underline"
                    >
                      Category{renderSortIndicator('category')}
                    </button>
                  </th>
                  <th className="px-3 py-2 font-bold">
                    <button
                      type="button"
                      onClick={() => handleSort('description')}
                      className="cursor-pointer font-bold hover:underline"
                    >
                      Description{renderSortIndicator('description')}
                    </button>
                  </th>
                  <th className="px-3 py-2 text-right font-bold">
                    <button
                      type="button"
                      onClick={() => handleSort('amount')}
                      className="cursor-pointer font-bold hover:underline"
                    >
                      Amount (₱){renderSortIndicator('amount')}
                    </button>
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border)]/60">
                {sortedExpenses.length === 0 ? (
                  <tr>
                    <td
                      colSpan={5}
                      className="px-4 py-12 text-center text-[var(--text-secondary)]"
                    >
                      No expenses logged yet.
                    </td>
                  </tr>
                ) : (
                  sortedExpenses.map((expense, idx) => (
                    <tr
                      key={expense.id}
                      className={
                        idx % 2 === 0
                          ? 'bg-[var(--card)]'
                          : 'bg-[var(--card-alt)]'
                      }
                    >
                      <td className="whitespace-nowrap px-3 py-2 text-[var(--text-primary)]">
                        {formatExpenseDate(expense.date)}
                      </td>
                      <td className="whitespace-nowrap px-3 py-2 font-bold">
                        <span
                          className={`inline-block rounded px-1.5 py-0.5 text-[11px] font-bold ${
                            expense.needWant === 'Need'
                              ? 'bg-[var(--accent)]/20 text-[var(--accent)]'
                              : 'bg-[var(--warning)]/20 text-[var(--warning)]'
                          }`}
                        >
                          {expense.needWant}
                        </span>
                      </td>
                      <td className="whitespace-nowrap px-3 py-2 text-[var(--text-primary)]">
                        {expense.category}
                      </td>
                      <td className="px-3 py-2 text-[var(--text-primary)]">
                        {expense.description}
                      </td>
                      <td className="whitespace-nowrap px-3 py-2 text-right font-semibold text-[var(--accent)]">
                        {formatPeso(expense.amount)}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>

          <div className="flex justify-end">
            <span className="text-[15px] font-bold text-[var(--accent)]">
              Grand Total: {formatPeso(grandTotal)}
            </span>
          </div>
        </div>

        {/* Category Breakdown */}
        <div className="flex flex-col gap-2">
          <h3 className="text-[15px] font-bold text-[var(--text-primary)]">
            Category Breakdown
          </h3>
          <div className="flex min-h-[320px] max-h-[420px] flex-col gap-2 overflow-y-auto rounded border border-[var(--border)] bg-[var(--bg)] p-2.5">
            {categoryTotals.length === 0 ? (
              <div className="flex flex-1 items-center justify-center text-sm text-[var(--text-secondary)]">
                No category data yet.
              </div>
            ) : (
              categoryTotals.map(({ category, total }) => {
                const pct =
                  grandTotal > 0 ? Math.round((total / grandTotal) * 100) : 0;
                return (
                  <div
                    key={category}
                    className="flex flex-col gap-2 rounded border border-[var(--border)] bg-[var(--card)] px-3 py-2.5"
                  >
                    <div className="flex items-center justify-between text-[13px]">
                      <span className="font-bold text-[var(--text-primary)]">
                        {CATEGORY_ICONS[category]} {category}
                      </span>
                      <span className="font-semibold text-[var(--accent)]">
                        {formatPeso(total)} ({pct}%)
                      </span>
                    </div>
                    <div className="h-1.5 w-full overflow-hidden rounded-full bg-[var(--bg)]">
                      <div
                        className="h-full transition-all duration-300"
                        style={{
                          width: `${pct}%`,
                          backgroundColor: CATEGORY_COLORS[category],
                        }}
                      />
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>
      </div>

      <ConfirmModal
        open={confirmClear}
        title="Are you sure?"
        message="Clear ALL expense history? This can't be undone."
        confirmLabel="Clear All"
        confirmVariant="danger"
        onConfirm={() => {
          onClearAll();
          setConfirmClear(false);
        }}
        onCancel={() => setConfirmClear(false)}
      />
    </div>
  );
};
