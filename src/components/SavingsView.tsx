import React, { useEffect, useState } from 'react';
import type { SavingsGoal } from '../types';
import {
  TITLES,
  formatPeso,
  getCurrentLevelXP,
  getRankTitle,
  xpForNextLevel,
} from '../store';
import { ConfirmModal } from './ConfirmModal';

interface SavingsViewProps {
  savingsGoal: number;
  currentSavings: number;
  savingsGoals: SavingsGoal[];
  totalXP: number;
  level: number;
  onSetSavingsGoal: (goal: number) => void;
  onDepositSavings: (amount: number) => {
    xpEarned: number;
    leveledUp: boolean;
    newLevel: number;
  };
  onWithdrawSavings: (amount: number) => {
    leveledDown: boolean;
    newLevel: number;
  };
  onAddSavingsGoal: (name: string, target: number) => void;
  onRemoveSavingsGoal: (id: string) => void;
  onClaimSavingsGoal: (id: string) => void;
}

export const SavingsView: React.FC<SavingsViewProps> = ({
  savingsGoal,
  currentSavings,
  savingsGoals,
  totalXP,
  level,
  onSetSavingsGoal,
  onDepositSavings,
  onWithdrawSavings,
  onAddSavingsGoal,
  onRemoveSavingsGoal,
  onClaimSavingsGoal,
}) => {
  const [goalInput, setGoalInput] = useState(savingsGoal.toFixed(2));
  const [depositInput, setDepositInput] = useState('');
  const [withdrawInput, setWithdrawInput] = useState('');
  const [goalNameInput, setGoalNameInput] = useState('');
  const [goalTargetInput, setGoalTargetInput] = useState('');

  const [levelFlash, setLevelFlash] = useState(false);
  const [toast, setToast] = useState<{
    message: string;
    variant: 'xp' | 'levelUp' | 'withdraw' | 'levelDown';
  } | null>(null);

  const [modalState, setModalState] = useState<{
    open: boolean;
    title: string;
    message: string;
    infoOnly?: boolean;
    confirmLabel?: string;
    confirmVariant?: 'danger' | 'success' | 'accent';
    onConfirm: () => void;
  }>({
    open: false,
    title: '',
    message: '',
    onConfirm: () => {},
  });

  useEffect(() => {
    setGoalInput(savingsGoal.toFixed(2));
  }, [savingsGoal]);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(null), 2500);
    return () => window.clearTimeout(timer);
  }, [toast]);

  const triggerLevelFlash = () => {
    setLevelFlash(true);
    window.setTimeout(() => setLevelFlash(false), 950);
  };

  const showError = (message: string) => {
    setModalState({
      open: true,
      title: 'Oops',
      message,
      infoOnly: true,
      onConfirm: () => setModalState((s) => ({ ...s, open: false })),
    });
  };

  const handleSetGoal = (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = parseFloat(goalInput.trim());
    if (Number.isNaN(parsed) || parsed <= 0) {
      showError('Enter a valid savings goal.');
      return;
    }
    onSetSavingsGoal(parsed);
  };

  const handleDeposit = (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = parseFloat(depositInput.trim());
    if (Number.isNaN(parsed) || parsed <= 0) {
      showError('Enter a valid amount to save.');
      return;
    }
    const { xpEarned, leveledUp, newLevel } = onDepositSavings(parsed);
    setDepositInput('');
    if (leveledUp) {
      triggerLevelFlash();
      setToast({
        message: `⬆ LEVEL UP! Now Level ${newLevel} — ${getRankTitle(newLevel)}`,
        variant: 'levelUp',
      });
    } else {
      setToast({
        message: `⚡ +${xpEarned} XP earned!`,
        variant: 'xp',
      });
    }
  };

  const handleWithdraw = (e: React.FormEvent) => {
    e.preventDefault();
    const parsed = parseFloat(withdrawInput.trim());
    if (Number.isNaN(parsed) || parsed <= 0) {
      showError('Enter a valid amount to withdraw.');
      return;
    }
    if (parsed > currentSavings) {
      showError(
        `You only have ${formatPeso(currentSavings)} saved. Can't withdraw more than that.`
      );
      return;
    }

    setModalState({
      open: true,
      title: 'Confirm Withdrawal',
      message: `Withdraw ${formatPeso(parsed)} from savings? This will deduct XP.`,
      infoOnly: false,
      confirmLabel: 'Withdraw',
      confirmVariant: 'danger',
      onConfirm: () => {
        const { leveledDown, newLevel } = onWithdrawSavings(parsed);
        setWithdrawInput('');
        setModalState((s) => ({ ...s, open: false }));
        if (leveledDown) {
          setToast({
            message: `⬇ LEVEL DOWN! Back to Level ${newLevel} — ${getRankTitle(newLevel)}`,
            variant: 'levelDown',
          });
        } else {
          setToast({
            message: '📤 Withdrawal recorded. XP deducted.',
            variant: 'withdraw',
          });
        }
      },
    });
  };

  const handleAddGoal = (e: React.FormEvent) => {
    e.preventDefault();
    const name = goalNameInput.trim();
    if (!name) {
      showError('Enter a name for the goal.');
      return;
    }
    const target = parseFloat(goalTargetInput.trim());
    if (Number.isNaN(target) || target <= 0) {
      showError('Enter a valid target amount.');
      return;
    }
    onAddSavingsGoal(name, target);
    setGoalNameInput('');
    setGoalTargetInput('');
  };

  const needed = Math.max(savingsGoal - currentSavings, 0);
  const pct =
    savingsGoal > 0
      ? Math.min(Math.floor((currentSavings / savingsGoal) * 100), 100)
      : 0;

  let motivationText = 'Set a goal and start saving!';
  let motivationColor = 'text-[var(--text-secondary)]';
  if (pct >= 100) {
    motivationText = '🎉 Goal reached! You actually did it. Nice.';
    motivationColor = 'text-[var(--success)]';
  } else if (pct >= 50) {
    motivationText = '💪 Halfway there! Keep going.';
    motivationColor = 'text-[var(--accent)]';
  } else if (pct > 0) {
    motivationText = "🚀 Every peso counts. Don't stop.";
    motivationColor = 'text-[var(--text-secondary)]';
  }

  const currentLevelXP = getCurrentLevelXP(totalXP, level);
  const neededXP = xpForNextLevel(level);
  const xpPct =
    neededXP > 0
      ? Math.min(Math.floor((currentLevelXP / neededXP) * 100), 100)
      : 100;
  const nextTitleIdx = Math.min(level + 1, TITLES.length - 1);

  return (
    <div className="relative flex flex-col gap-2.5">
      {/* Toast Notification */}
      {toast && (
        <div
          role="status"
          className={`fixed top-16 left-1/2 z-50 -translate-x-1/2 rounded-lg border-2 px-5 py-2.5 text-sm font-bold shadow-xl ${
            toast.variant === 'levelUp'
              ? 'border-[var(--warning)] bg-[var(--warning)] text-slate-950'
              : toast.variant === 'levelDown'
                ? 'border-[var(--danger)] bg-[var(--danger)] text-white'
                : toast.variant === 'xp'
                  ? 'border-[var(--accent)] bg-[var(--card)] text-[var(--text-primary)]'
                  : 'border-[var(--border)] bg-[var(--card)] text-[var(--text-primary)]'
          }`}
        >
          {toast.message}
        </div>
      )}

      {/* NORTH: Full-width XP Bar */}
      <section className="rounded-lg border border-[var(--border)] bg-[var(--card)] px-4 py-2.5">
        <div className="mb-1 flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-[14px] font-bold text-[var(--warning)]">
            ⚡ Experience Points
          </h2>
          <span className="text-[11px] text-[var(--text-secondary)]">
            +1 XP per ₱10 saved • Minimum +5 XP per deposit
          </span>
        </div>
        <div className="relative h-6 w-full overflow-hidden rounded border border-[var(--border)] bg-[var(--bg)]">
          <div
            className="h-full bg-[var(--warning)] transition-all duration-300"
            style={{ width: `${xpPct}%` }}
          />
          <span className="absolute inset-0 flex items-center justify-center text-xs font-bold text-[var(--text-primary)] drop-shadow-[0_1px_1px_rgba(0,0,0,0.55)]">
            {currentLevelXP} / {neededXP} XP
          </span>
        </div>
      </section>

      {/* CENTER: Left Compact Info Column | Right Goals Column */}
      <div className="grid grid-cols-1 gap-3 lg:grid-cols-[370px_1fr]">
        {/* Left Column */}
        <div className="flex flex-col gap-2.5">
          {/* Set Savings Goal Card */}
          <form
            onSubmit={handleSetGoal}
            className="flex flex-col gap-2 rounded-lg border border-[var(--accent)] bg-[var(--card)] p-3"
          >
            <h3 className="text-[14px] font-bold text-[var(--accent)]">
              🎯 Set Savings Goal
            </h3>
            <div className="flex items-center gap-2">
              <label
                htmlFor="savings-goal-amount"
                className="sr-only"
              >
                Goal Amount (₱)
              </label>
              <input
                id="savings-goal-amount"
                type="number"
                step="0.01"
                min="0.01"
                value={goalInput}
                onChange={(e) => setGoalInput(e.target.value)}
                placeholder="1000.00"
                className="min-w-0 flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] focus:border-[var(--accent)] focus:outline-none"
              />
              <button
                type="submit"
                className="cursor-pointer shrink-0 rounded-lg bg-[var(--accent)] px-3.5 py-1.5 text-[13px] font-bold text-white transition hover:brightness-110"
              >
                Set Goal
              </button>
            </div>
          </form>

          {/* Add / Withdraw Savings Card */}
          <div className="flex flex-col gap-2 rounded-lg border border-[var(--success)] bg-[var(--card)] p-3">
            <h3 className="text-[14px] font-bold text-[var(--success)]">
              💵 Add / Withdraw Savings
            </h3>

            <form onSubmit={handleDeposit} className="flex items-center gap-2">
              <label htmlFor="deposit-amount" className="sr-only">
                Amount to Save (₱)
              </label>
              <input
                id="deposit-amount"
                type="number"
                step="0.01"
                min="0.01"
                value={depositInput}
                onChange={(e) => setDepositInput(e.target.value)}
                placeholder="Save ₱0.00"
                className="min-w-0 flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] placeholder:text-[var(--text-secondary)] focus:border-[var(--accent)] focus:outline-none"
              />
              <button
                type="submit"
                className="cursor-pointer shrink-0 rounded-lg bg-[var(--success)] px-3 py-1.5 text-[12px] font-bold text-white transition hover:brightness-110"
              >
                Add Savings +XP
              </button>
            </form>

            <form onSubmit={handleWithdraw} className="flex items-center gap-2">
              <label htmlFor="withdraw-amount" className="sr-only">
                Amount to Withdraw (₱)
              </label>
              <input
                id="withdraw-amount"
                type="number"
                step="0.01"
                min="0.01"
                value={withdrawInput}
                onChange={(e) => setWithdrawInput(e.target.value)}
                placeholder="Withdraw ₱0.00"
                className="min-w-0 flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] placeholder:text-[var(--text-secondary)] focus:border-[var(--accent)] focus:outline-none"
              />
              <button
                type="submit"
                className="cursor-pointer shrink-0 rounded-lg bg-[var(--danger)] px-3 py-1.5 text-[12px] font-bold text-white transition hover:brightness-110"
              >
                Withdraw −1 XP
              </button>
            </form>
          </div>

          {/* Savings Progress Card */}
          <div className="flex flex-col gap-2 rounded-lg border border-[var(--border)] bg-[var(--card)] p-3">
            <div className="flex items-center justify-between">
              <h3 className="text-[14px] font-bold text-[var(--text-primary)]">
                📈 Savings Progress
              </h3>
              <span className="text-xs text-[var(--text-secondary)]">
                Goal: {formatPeso(savingsGoal)}
              </span>
            </div>
            <div className="relative h-6 w-full overflow-hidden rounded border border-[var(--border)] bg-[var(--bg)]">
              <div
                className="h-full bg-[var(--success)] transition-all duration-300"
                style={{ width: `${pct}%` }}
              />
              <span className="absolute inset-0 flex items-center justify-center text-xs font-bold text-[var(--text-primary)] drop-shadow-[0_1px_1px_rgba(0,0,0,0.45)]">
                {pct}% of goal reached
              </span>
            </div>
            <p className={`text-xs font-medium ${motivationColor}`}>
              {motivationText}
            </p>
            <div className="grid grid-cols-2 gap-2">
              <div className="rounded border border-[var(--border)] bg-[var(--bg)] px-2 py-1.5 text-center">
                <p className="text-[10px] text-[var(--success)]">Saved</p>
                <p className="text-sm font-bold text-[var(--success)]">
                  {formatPeso(currentSavings)}
                </p>
              </div>
              <div className="rounded border border-[var(--border)] bg-[var(--bg)] px-2 py-1.5 text-center">
                <p className="text-[10px] text-[var(--warning)]">
                  Still Needed
                </p>
                <p className="text-sm font-bold text-[var(--warning)]">
                  {formatPeso(needed)}
                </p>
              </div>
            </div>
          </div>

          {/* Saver Rank Badge Card */}
          <div
            className={`flex flex-col items-center gap-1 rounded-lg border border-[var(--accent)] bg-[var(--card)] p-3 text-center ${
              levelFlash ? 'animate-level-flash' : ''
            }`}
          >
            <h3 className="text-[14px] font-bold text-[var(--accent)]">
              🏆 Saver Rank
            </h3>
            <div className="flex items-baseline gap-2.5">
              <p
                className={`text-2xl font-bold ${
                  levelFlash
                    ? 'text-[var(--warning)]'
                    : 'text-[var(--text-primary)]'
                }`}
              >
                LEVEL {level}
              </p>
              <p className="text-base font-bold text-[var(--warning)]">
                {getRankTitle(level)}
              </p>
            </div>
            <hr className="my-0.5 w-48 border-[var(--border)]" />
            <p className="text-[11px] text-[var(--text-secondary)]">
              {currentLevelXP} / {neededXP} XP • Total: {totalXP} XP • Next:{' '}
              {TITLES[nextTitleIdx]}
            </p>
          </div>
        </div>

        {/* Right Column: Savings Goals */}
        <div className="flex flex-col gap-2.5">
          <h2 className="text-[15px] font-bold text-[var(--text-primary)]">
            🎯 Savings Goals
          </h2>

          {/* Add Goal Form */}
          <form
            onSubmit={handleAddGoal}
            className="flex flex-wrap items-center gap-2 rounded-lg border border-[var(--accent)] bg-[var(--card)] px-3.5 py-2.5"
          >
            <label
              htmlFor="goal-name"
              className="text-[13px] text-[var(--text-secondary)]"
            >
              Goal Name:
            </label>
            <input
              id="goal-name"
              type="text"
              value={goalNameInput}
              onChange={(e) => setGoalNameInput(e.target.value)}
              placeholder="e.g. New Phone"
              className="min-w-[140px] flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] placeholder:text-[var(--text-secondary)] focus:border-[var(--accent)] focus:outline-none"
            />

            <label
              htmlFor="goal-target"
              className="text-[13px] text-[var(--text-secondary)]"
            >
              Target (₱):
            </label>
            <input
              id="goal-target"
              type="number"
              step="0.01"
              min="0.01"
              value={goalTargetInput}
              onChange={(e) => setGoalTargetInput(e.target.value)}
              placeholder="0.00"
              className="w-28 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] placeholder:text-[var(--text-secondary)] focus:border-[var(--accent)] focus:outline-none"
            />

            <button
              type="submit"
              className="cursor-pointer rounded-lg bg-[var(--accent)] px-4 py-1.5 text-[13px] font-bold text-white transition hover:brightness-110"
            >
              Add Goal
            </button>
          </form>

          {/* Goals List */}
          <div className="flex min-h-[340px] flex-1 flex-col gap-2 rounded-lg border border-[var(--border)] bg-[var(--bg)] p-3">
            {savingsGoals.length === 0 ? (
              <p className="px-2 py-3 text-xs text-[var(--text-secondary)]">
                No savings goals yet. Add one above!
              </p>
            ) : (
              savingsGoals.map((goal) => {
                const target = goal.targetAmount;
                const goalPct =
                  target > 0
                    ? Math.min(Math.floor((currentSavings / target) * 100), 100)
                    : 0;
                const canAfford = currentSavings >= target;
                const achieved = goal.achieved;

                const borderClass = achieved
                  ? 'border-[var(--success)]'
                  : canAfford
                    ? 'border-[var(--warning)]'
                    : 'border-[var(--border)]';

                const fillClass = achieved
                  ? 'bg-[var(--success)]'
                  : canAfford
                    ? 'bg-[var(--warning)]'
                    : 'bg-[var(--accent)]';

                return (
                  <div
                    key={goal.id}
                    className={`flex flex-wrap items-center justify-between gap-3 rounded-lg border bg-[var(--card)] px-3.5 py-3 ${borderClass}`}
                  >
                    <div className="flex min-w-[200px] flex-1 flex-col gap-1.5">
                      <div className="flex items-center justify-between gap-2">
                        <span
                          className={`text-[13px] font-bold ${
                            achieved
                              ? 'text-[var(--success)]'
                              : 'text-[var(--text-primary)]'
                          }`}
                        >
                          {goal.name}
                        </span>
                        <span className="text-[13px] text-[var(--text-secondary)]">
                          Target: {formatPeso(target)}
                        </span>
                      </div>

                      <div className="relative h-5 w-full overflow-hidden rounded border border-[var(--border)] bg-[var(--bg)]">
                        <div
                          className={`h-full transition-all duration-300 ${fillClass}`}
                          style={{ width: `${achieved ? 100 : goalPct}%` }}
                        />
                        <span className="absolute inset-0 flex items-center justify-center text-[11px] font-bold text-[var(--text-primary)] drop-shadow-[0_1px_1px_rgba(0,0,0,0.45)]">
                          {achieved
                            ? '✅ Goal Achieved!'
                            : `${goalPct}% — ${formatPeso(
                                Math.min(currentSavings, target)
                              )} saved of ${formatPeso(target)}`}
                        </span>
                      </div>
                    </div>

                    <div className="flex flex-col items-center gap-1.5">
                      {achieved ? (
                        <span className="text-[13px] font-bold text-[var(--success)]">
                          ✅ Achieved
                        </span>
                      ) : canAfford ? (
                        <button
                          type="button"
                          aria-label={`Claim ${goal.name}`}
                          onClick={() =>
                            setModalState({
                              open: true,
                              title: 'Confirm Claim',
                              message: `Claim "${goal.name}"? This will deduct ${formatPeso(
                                target
                              )} from your savings.`,
                              infoOnly: false,
                              confirmLabel: 'Claim',
                              confirmVariant: 'success',
                              onConfirm: () => {
                                onClaimSavingsGoal(goal.id);
                                setModalState((s) => ({ ...s, open: false }));
                              },
                            })
                          }
                          className="w-full cursor-pointer rounded-lg bg-[var(--success)] px-3 py-1.5 text-xs font-bold text-white transition hover:brightness-110"
                        >
                          ✔ Claim
                        </button>
                      ) : null}

                      <button
                        type="button"
                        aria-label={`Remove ${goal.name}`}
                        onClick={() =>
                          setModalState({
                            open: true,
                            title: 'Confirm',
                            message: `Remove "${goal.name}"?`,
                            infoOnly: false,
                            confirmLabel: 'Remove',
                            confirmVariant: 'danger',
                            onConfirm: () => {
                              onRemoveSavingsGoal(goal.id);
                              setModalState((s) => ({ ...s, open: false }));
                            },
                          })
                        }
                        className="w-full cursor-pointer rounded-lg bg-[var(--danger)] px-3 py-1.5 text-xs font-bold text-white transition hover:brightness-110"
                      >
                        🗑 Remove
                      </button>
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>
      </div>

      <ConfirmModal
        open={modalState.open}
        title={modalState.title}
        message={modalState.message}
        infoOnly={modalState.infoOnly}
        confirmLabel={modalState.confirmLabel}
        confirmVariant={modalState.confirmVariant}
        onConfirm={modalState.onConfirm}
        onCancel={() => setModalState((s) => ({ ...s, open: false }))}
      />
    </div>
  );
};
