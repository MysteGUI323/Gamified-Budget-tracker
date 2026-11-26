import React, { useEffect, useMemo, useState } from 'react';
import { CATEGORIES, type Expense, type ExpenseCategory, type NeedWant } from '../types';
import { formatExpenseDate, formatPeso } from '../store';
import { ConfirmModal } from './ConfirmModal';

interface ExpenseViewProps {
  expenses: Expense[];
  onAddExpense: (
    description: string,
    amount: number,
    category: ExpenseCategory,
    needWant: NeedWant
  ) => void;
  onUpdateExpense: (
    id: string,
    description: string,
    amount: number,
    category: ExpenseCategory,
    needWant: NeedWant
  ) => void;
  onRemoveExpense: (id: string) => void;
}

export const ExpenseView: React.FC<ExpenseViewProps> = ({
  expenses,
  onAddExpense,
  onUpdateExpense,
  onRemoveExpense,
}) => {
  const [searchText, setSearchText] = useState('');
  const [filterCategory, setFilterCategory] = useState<string>('All Categories');
  const [selectedId, setSelectedId] = useState<string | null>(null);

  // Add / Edit Expense Modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [desc, setDesc] = useState('');
  const [amountStr, setAmountStr] = useState('');
  const [category, setCategory] = useState<ExpenseCategory>('Food');
  const [needWant, setNeedWant] = useState<NeedWant>('Need');
  const [formError, setFormError] = useState<string | null>(null);

  // Confirm / alert modal state
  const [confirmState, setConfirmState] = useState<{
    open: boolean;
    title: string;
    message: string;
    infoOnly?: boolean;
    onConfirm: () => void;
  }>({
    open: false,
    title: '',
    message: '',
    onConfirm: () => {},
  });

  useEffect(() => {
    if (!modalOpen) return;
    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setModalOpen(false);
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [modalOpen]);

  const filteredExpenses = useMemo(() => {
    const q = searchText.trim().toLowerCase();
    return expenses.filter((e) => {
      const matchesText = !q || e.description.toLowerCase().includes(q);
      const matchesCat =
        filterCategory === 'All Categories' || e.category === filterCategory;
      return matchesText && matchesCat;
    });
  }, [expenses, searchText, filterCategory]);

  const filteredTotal = useMemo(
    () => filteredExpenses.reduce((sum, e) => sum + e.amount, 0),
    [filteredExpenses]
  );

  const openAddModal = () => {
    setEditingId(null);
    setDesc('');
    setAmountStr('');
    setCategory('Food');
    setNeedWant('Need');
    setFormError(null);
    setModalOpen(true);
  };

  const openEditModal = (expense?: Expense) => {
    const target =
      expense ?? filteredExpenses.find((e) => e.id === selectedId);
    if (!target) {
      setConfirmState({
        open: true,
        title: 'Oops',
        message: 'Select an expense to edit first.',
        infoOnly: true,
        onConfirm: () => setConfirmState((s) => ({ ...s, open: false })),
      });
      return;
    }
    setEditingId(target.id);
    setDesc(target.description);
    setAmountStr(target.amount.toFixed(2));
    setCategory(target.category);
    setNeedWant(target.needWant);
    setFormError(null);
    setModalOpen(true);
  };

  const handleModalSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = desc.trim();
    if (!trimmed) {
      setFormError("Description can't be empty.");
      return;
    }
    const parsed = parseFloat(amountStr.trim());
    if (Number.isNaN(parsed) || parsed <= 0) {
      setFormError('Enter a valid amount greater than 0.');
      return;
    }
    if (editingId) {
      onUpdateExpense(editingId, trimmed, parsed, category, needWant);
    } else {
      onAddExpense(trimmed, parsed, category, needWant);
    }
    setModalOpen(false);
  };

  const handleRemoveSelected = () => {
    if (!selectedId || !filteredExpenses.some((e) => e.id === selectedId)) {
      setConfirmState({
        open: true,
        title: 'Oops',
        message: 'Select an expense to remove first.',
        infoOnly: true,
        onConfirm: () => setConfirmState((s) => ({ ...s, open: false })),
      });
      return;
    }
    const targetId = selectedId;
    setConfirmState({
      open: true,
      title: 'Confirm',
      message: 'Remove this expense?',
      infoOnly: false,
      onConfirm: () => {
        onRemoveExpense(targetId);
        setSelectedId(null);
        setConfirmState((s) => ({ ...s, open: false }));
      },
    });
  };

  return (
    <div className="flex flex-col gap-3">
      {/* Search / Filter Card */}
      <section className="rounded-lg border border-[var(--accent)] bg-[var(--card)] px-4 py-3.5">
        <h2 className="mb-2.5 text-[15px] font-bold text-[var(--accent)]">
          🔍 Search Expenses
        </h2>
        <div className="flex flex-wrap items-center gap-2.5">
          <label
            htmlFor="expense-search"
            className="text-[13px] text-[var(--text-secondary)]"
          >
            Description:
          </label>
          <input
            id="expense-search"
            type="text"
            value={searchText}
            onChange={(e) => setSearchText(e.target.value)}
            placeholder="Search by description..."
            className="min-w-[180px] flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] placeholder:text-[var(--text-secondary)] focus:border-[var(--accent)] focus:outline-none"
          />

          <label
            htmlFor="expense-cat-filter"
            className="text-[13px] text-[var(--text-secondary)]"
          >
            Category:
          </label>
          <select
            id="expense-cat-filter"
            value={filterCategory}
            onChange={(e) => setFilterCategory(e.target.value)}
            className="rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] focus:border-[var(--accent)] focus:outline-none"
          >
            <option value="All Categories">All Categories</option>
            {CATEGORIES.map((cat) => (
              <option key={cat} value={cat}>
                {cat}
              </option>
            ))}
          </select>

          <button
            type="button"
            onClick={openAddModal}
            className="cursor-pointer rounded-lg bg-[var(--accent)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
          >
            ＋ Add Expense
          </button>
        </div>
      </section>

      {/* Filtered Expense List */}
      <section className="flex flex-col gap-2">
        <h2 className="text-[15px] font-bold text-[var(--text-primary)]">
          📋 Recent Expenses
        </h2>

        <div className="min-h-[340px] max-h-[460px] overflow-y-auto rounded border border-[var(--border)] bg-[var(--card)]">
          {filteredExpenses.length === 0 ? (
            <div className="flex h-[320px] items-center justify-center px-4 text-center text-sm text-[var(--text-secondary)]">
              {expenses.length === 0
                ? 'No expenses logged yet. Click "＋ Add Expense" to start.'
                : 'No expenses match your filter.'}
            </div>
          ) : (
            <ul
              className="divide-y divide-[var(--border)]/40"
              aria-label="Expense list"
            >
              {filteredExpenses.map((expense, idx) => {
                const isSelected = expense.id === selectedId;
                const isNeed = expense.needWant === 'Need';
                return (
                  <li key={expense.id}>
                    <button
                      type="button"
                      aria-pressed={isSelected}
                      onClick={() =>
                        setSelectedId(isSelected ? null : expense.id)
                      }
                      onDoubleClick={() => openEditModal(expense)}
                      className={`flex w-full cursor-pointer items-center justify-between gap-3 px-3 py-2.5 text-left text-[13px] transition ${
                        isSelected
                          ? 'bg-[var(--accent)] text-white'
                          : idx % 2 === 0
                            ? 'bg-[var(--card)] text-[var(--text-primary)] hover:bg-[var(--input)]/60'
                            : 'bg-[var(--card-alt)] text-[var(--text-primary)] hover:bg-[var(--input)]/60'
                      }`}
                    >
                      <div className="flex min-w-0 flex-wrap items-center gap-2">
                        <span
                          className={`inline-block rounded px-1.5 py-0.5 text-[11px] font-bold ${
                            isSelected
                              ? 'bg-white/20 text-white'
                              : isNeed
                                ? 'bg-[var(--success)]/20 text-[var(--success)]'
                                : 'bg-[var(--warning)]/20 text-[var(--warning)]'
                          }`}
                        >
                          [{expense.needWant}]
                        </span>
                        <span
                          className={
                            isSelected
                              ? 'text-white/85'
                              : 'text-[var(--text-secondary)]'
                          }
                        >
                          [{formatExpenseDate(expense.date)}]
                        </span>
                        <span className="font-medium">{expense.category}</span>
                        <span
                          className={
                            isSelected
                              ? 'text-white/80'
                              : 'text-[var(--text-secondary)]'
                          }
                        >
                          —
                        </span>
                        <span className="truncate font-semibold">
                          {expense.description}
                        </span>
                      </div>
                      <span className="shrink-0 font-bold">
                        {formatPeso(expense.amount)}
                      </span>
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
          <span className="text-xs text-[var(--text-secondary)]">
            Click an entry to select it, or double-click to edit
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => openEditModal()}
              className="cursor-pointer rounded-lg bg-[var(--accent)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
            >
              ✏️ Edit Selected
            </button>
            <button
              type="button"
              onClick={handleRemoveSelected}
              className="cursor-pointer rounded-lg bg-[var(--danger)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
            >
              🗑 Remove Selected
            </button>
          </div>
        </div>
      </section>

      {/* Bottom Total Bar */}
      <div className="flex justify-end pt-1">
        <span className="text-[15px] font-bold text-[var(--accent)]">
          Total: {formatPeso(filteredTotal)}
          {filteredExpenses.length < expenses.length
            ? ` (${filteredExpenses.length} of ${expenses.length} shown)`
            : ''}
        </span>
      </div>

      {/* Add / Edit Expense Modal Dialog */}
      {modalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="expense-modal-title"
        >
          <form
            onSubmit={handleModalSubmit}
            className="w-full max-w-[480px] rounded-xl border border-[var(--border)] bg-[var(--bg)] p-6 shadow-2xl"
          >
            <h3
              id="expense-modal-title"
              className="mb-3.5 text-[15px] font-bold text-[var(--accent)]"
            >
              {editingId ? '✏️ Edit Expense' : '➕ Add New Expense'}
            </h3>

            <div className="rounded-lg border border-[var(--border)] bg-[var(--card)] p-4">
              <div className="grid grid-cols-[110px_1fr] items-center gap-x-3 gap-y-3.5">
                <label
                  htmlFor="add-desc"
                  className="text-[13px] text-[var(--text-secondary)]"
                >
                  Description:
                </label>
                <input
                  id="add-desc"
                  type="text"
                  autoFocus
                  value={desc}
                  onChange={(e) => setDesc(e.target.value)}
                  placeholder="e.g. Lunch at canteen"
                  className="rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] placeholder:text-[var(--text-secondary)] focus:border-[var(--accent)] focus:outline-none"
                />

                <label
                  htmlFor="add-amount"
                  className="text-[13px] text-[var(--text-secondary)]"
                >
                  Amount (₱):
                </label>
                <input
                  id="add-amount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  value={amountStr}
                  onChange={(e) => setAmountStr(e.target.value)}
                  placeholder="0.00"
                  className="rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] placeholder:text-[var(--text-secondary)] focus:border-[var(--accent)] focus:outline-none"
                />

                <label
                  htmlFor="add-category"
                  className="text-[13px] text-[var(--text-secondary)]"
                >
                  Category:
                </label>
                <select
                  id="add-category"
                  value={category}
                  onChange={(e) => setCategory(e.target.value as ExpenseCategory)}
                  className="rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] focus:border-[var(--accent)] focus:outline-none"
                >
                  {CATEGORIES.map((cat) => (
                    <option key={cat} value={cat}>
                      {cat}
                    </option>
                  ))}
                </select>

                <span className="text-[13px] text-[var(--text-secondary)]">
                  Type:
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    aria-pressed={needWant === 'Need'}
                    onClick={() => setNeedWant('Need')}
                    className={`cursor-pointer rounded-2xl px-3.5 py-1.5 text-[13px] font-bold transition ${
                      needWant === 'Need'
                        ? 'bg-[var(--accent)] text-white'
                        : 'bg-[var(--border)] text-[var(--text-secondary)] hover:brightness-110'
                    }`}
                  >
                    ✅ Need
                  </button>
                  <button
                    type="button"
                    aria-pressed={needWant === 'Want'}
                    onClick={() => setNeedWant('Want')}
                    className={`cursor-pointer rounded-2xl px-3.5 py-1.5 text-[13px] font-bold transition ${
                      needWant === 'Want'
                        ? 'bg-[var(--warning)] text-white'
                        : 'bg-[var(--border)] text-[var(--text-secondary)] hover:brightness-110'
                    }`}
                  >
                    🛍 Want
                  </button>
                </div>
              </div>

              {formError && (
                <p className="mt-3 text-xs font-semibold text-[var(--danger)]">
                  {formError}
                </p>
              )}
            </div>

            <div className="mt-4 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="cursor-pointer rounded-lg bg-[var(--warning)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="cursor-pointer rounded-lg bg-[var(--accent)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
              >
                {editingId ? 'Save Changes' : 'Add Expense'}
              </button>
            </div>
          </form>
        </div>
      )}

      <ConfirmModal
        open={confirmState.open}
        title={confirmState.title}
        message={confirmState.message}
        infoOnly={confirmState.infoOnly}
        confirmLabel="Remove"
        confirmVariant="danger"
        onConfirm={confirmState.onConfirm}
        onCancel={() => setConfirmState((s) => ({ ...s, open: false }))}
      />
    </div>
  );
};
