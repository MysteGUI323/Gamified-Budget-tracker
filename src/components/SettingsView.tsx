import React, { useEffect, useRef, useState } from 'react';
import type { AppState, ThemeName } from '../types';
import { THEME_OPTIONS } from '../themes';
import { parseSaveFile, serializeSaveFile } from '../store';
import { ConfirmModal } from './ConfirmModal';

const ADMIN_PASSWORD = 'Admin_Tools';

interface SettingsViewProps {
  state: AppState;
  currentTheme: ThemeName;
  onApplyTheme: (theme: ThemeName) => void;
  onImportState: (restored: AppState) => void;
  onResetSavings: () => void;
  onResetXP: () => void;
  onResetSavingsAndXP: () => void;
  onFullReset: () => void;
}

export const SettingsView: React.FC<SettingsViewProps> = ({
  state,
  currentTheme,
  onApplyTheme,
  onImportState,
  onResetSavings,
  onResetXP,
  onResetSavingsAndXP,
  onFullReset,
}) => {
  const [selectedTheme, setSelectedTheme] = useState<ThemeName>(currentTheme);
  const [password, setPassword] = useState('');
  const [adminUnlocked, setAdminUnlocked] = useState(false);
  const [lockStatus, setLockStatus] = useState<{
    text: string;
    variant: 'locked' | 'unlocked' | 'error';
  }>({ text: 'Status: Locked', variant: 'locked' });
  const [shaking, setShaking] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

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
    setSelectedTheme(currentTheme);
  }, [currentTheme]);

  const handleUnlock = (e: React.FormEvent) => {
    e.preventDefault();
    if (password === ADMIN_PASSWORD) {
      setAdminUnlocked(true);
      setPassword('');
      setLockStatus({ text: 'Status: Unlocked', variant: 'unlocked' });
    } else {
      setPassword('');
      setLockStatus({ text: 'Status: Wrong password.', variant: 'error' });
      setShaking(true);
      window.setTimeout(() => setShaking(false), 320);
    }
  };

  const handleLock = () => {
    setAdminUnlocked(false);
    setPassword('');
    setLockStatus({ text: 'Status: Locked', variant: 'locked' });
  };

  const handleExportBackup = () => {
    const content = serializeSaveFile(state);
    const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'budget_tracker_save.dat';
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleImportFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    try {
      const text = await file.text();
      const restored = parseSaveFile(text);
      onImportState(restored);
      setModalState({
        open: true,
        title: 'Backup Restored',
        message: `Imported ${restored.expenses.length} expenses and ${restored.savingsGoals.length} savings goals.`,
        infoOnly: true,
        onConfirm: () => setModalState((s) => ({ ...s, open: false })),
      });
    } catch {
      setModalState({
        open: true,
        title: 'Oops',
        message: 'Could not read that backup file.',
        infoOnly: true,
        onConfirm: () => setModalState((s) => ({ ...s, open: false })),
      });
    }
  };

  const confirmAndRun = (
    message: string,
    doneMessage: string,
    action: () => void
  ) => {
    setModalState({
      open: true,
      title: 'Confirm Admin Action',
      message,
      infoOnly: false,
      confirmLabel: 'Confirm',
      confirmVariant: 'danger',
      onConfirm: () => {
        action();
        setModalState({
          open: true,
          title: 'Admin',
          message: doneMessage,
          infoOnly: true,
          onConfirm: () => setModalState((s) => ({ ...s, open: false })),
        });
      },
    });
  };

  return (
    <div className="flex flex-col gap-3">
      {/* Appearance Card */}
      <section className="rounded-lg border border-[var(--accent)] bg-[var(--card)] p-4">
        <h2 className="text-[15px] font-bold text-[var(--accent)]">
          🎨 Appearance
        </h2>
        <p className="mt-1 text-[13px] text-[var(--text-secondary)]">
          Change the app color theme. Applies instantly and saves with your
          data.
        </p>

        <div className="mt-3 flex flex-wrap items-center gap-2.5">
          <label
            htmlFor="theme-select"
            className="text-[13px] text-[var(--text-secondary)]"
          >
            Theme:
          </label>
          <select
            id="theme-select"
            value={selectedTheme}
            onChange={(e) => setSelectedTheme(e.target.value as ThemeName)}
            className="min-w-[200px] flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] focus:border-[var(--accent)] focus:outline-none"
          >
            {THEME_OPTIONS.map((t) => (
              <option key={t} value={t}>
                {t}
              </option>
            ))}
          </select>
          <button
            type="button"
            onClick={() => onApplyTheme(selectedTheme)}
            className="cursor-pointer rounded-lg bg-[var(--accent)] px-4 py-1.5 text-[13px] font-bold text-white transition hover:brightness-110"
          >
            Apply
          </button>
        </div>
      </section>

      {/* Persistence & Backup Card */}
      <section className="rounded-lg border border-[var(--border)] bg-[var(--card)] p-4">
        <h2 className="text-[15px] font-bold text-[var(--accent)]">
          💾 Persistence &amp; Backup
        </h2>
        <p className="mt-1 text-[13px] text-[var(--text-secondary)]">
          Export a Desktop-compatible <code>.dat</code> save file or import an
          existing save file (v2.0 and v3.0 supported).
        </p>

        <div className="mt-3 flex flex-wrap items-center gap-2.5">
          <button
            type="button"
            onClick={handleExportBackup}
            className="cursor-pointer rounded-lg bg-[var(--accent)] px-4 py-1.5 text-[13px] font-bold text-white transition hover:brightness-110"
          >
            Export .dat Backup
          </button>
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            className="cursor-pointer rounded-lg border border-[var(--border)] bg-[var(--input)] px-4 py-1.5 text-[13px] font-bold text-[var(--text-primary)] transition hover:brightness-110"
          >
            Import .dat Backup
          </button>
          <input
            ref={fileInputRef}
            type="file"
            accept=".dat,.txt"
            onChange={handleImportFile}
            className="hidden"
            aria-label="Import backup file"
          />
        </div>
      </section>

      {/* Admin Access Card */}
      <section className="rounded-lg border border-[var(--border)] bg-[var(--card)] p-4">
        <h2 className="text-[15px] font-bold text-[var(--accent)]">
          [ SETTINGS ] Admin Access
        </h2>
        <p className="mt-1 text-[13px] text-[var(--text-secondary)]">
          Enter the admin password to unlock developer tools.
        </p>

        <form
          onSubmit={handleUnlock}
          className="mt-3 flex flex-wrap items-center gap-2.5"
        >
          <label
            htmlFor="admin-password"
            className="text-[13px] text-[var(--text-secondary)]"
          >
            Password:
          </label>
          <input
            id="admin-password"
            type="password"
            value={password}
            disabled={adminUnlocked}
            onChange={(e) => setPassword(e.target.value)}
            className={`min-w-[180px] flex-1 rounded border border-[var(--border)] bg-[var(--input)] px-2.5 py-1.5 text-[13px] text-[var(--text-primary)] focus:border-[var(--accent)] focus:outline-none disabled:opacity-60 ${
              shaking ? 'animate-shake' : ''
            }`}
          />
          <button
            type="submit"
            disabled={adminUnlocked}
            className="cursor-pointer rounded-lg bg-[var(--accent)] px-4 py-1.5 text-[13px] font-bold text-white transition hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-50"
          >
            Unlock
          </button>
        </form>

        <p
          className={`mt-2.5 text-[13px] font-bold ${
            lockStatus.variant === 'unlocked'
              ? 'text-[var(--success)]'
              : 'text-[var(--danger)]'
          }`}
        >
          {lockStatus.text}
        </p>
      </section>

      {/* Admin Developer Tools (Visible when unlocked) */}
      {adminUnlocked && (
        <section className="flex flex-col gap-3 pt-2">
          <div className="flex items-center justify-between">
            <h2 className="text-[15px] font-bold text-[var(--warning)]">
              [ ADMIN ] Developer Tools
            </h2>
            <button
              type="button"
              onClick={handleLock}
              className="cursor-pointer rounded-lg bg-[var(--danger)] px-4 py-1.5 text-[13px] font-bold text-white transition hover:brightness-110"
            >
              Lock Admin
            </button>
          </div>

          <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
            <div className="flex flex-col justify-between gap-3 rounded-lg border border-[var(--warning)] bg-[var(--card)] p-3.5">
              <div>
                <h3 className="text-[13px] font-bold text-[var(--warning)]">
                  Reset Savings Progress
                </h3>
                <p className="mt-1 text-[11px] text-[var(--text-secondary)]">
                  Clears current savings amount and resets goal back to
                  ₱1,000.00.
                </p>
              </div>
              <button
                type="button"
                onClick={() =>
                  confirmAndRun(
                    'Reset savings to zero and goal to ₱1,000.00?',
                    'Savings reset.',
                    onResetSavings
                  )
                }
                className="w-fit cursor-pointer rounded-lg bg-[var(--warning)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
              >
                Reset Savings
              </button>
            </div>

            <div className="flex flex-col justify-between gap-3 rounded-lg border border-[var(--warning)] bg-[var(--card)] p-3.5">
              <div>
                <h3 className="text-[13px] font-bold text-[var(--warning)]">
                  Reset XP &amp; Level
                </h3>
                <p className="mt-1 text-[11px] text-[var(--text-secondary)]">
                  Wipes all XP and sets level back to 1 (Broke Boy). Savings
                  amount is kept.
                </p>
              </div>
              <button
                type="button"
                onClick={() =>
                  confirmAndRun(
                    'Reset all XP and level back to 1?',
                    'XP reset.',
                    onResetXP
                  )
                }
                className="w-fit cursor-pointer rounded-lg bg-[var(--warning)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
              >
                Reset XP
              </button>
            </div>

            <div className="flex flex-col justify-between gap-3 rounded-lg border border-[var(--danger)] bg-[var(--card)] p-3.5">
              <div>
                <h3 className="text-[13px] font-bold text-[var(--danger)]">
                  Reset Savings + XP
                </h3>
                <p className="mt-1 text-[11px] text-[var(--text-secondary)]">
                  Full savings tab wipe — clears savings, goal, XP, and level
                  all at once.
                </p>
              </div>
              <button
                type="button"
                onClick={() =>
                  confirmAndRun(
                    'Full reset: savings, goal, XP, and level will all be cleared. Sure?',
                    'Full savings reset done.',
                    onResetSavingsAndXP
                  )
                }
                className="w-fit cursor-pointer rounded-lg bg-[var(--danger)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
              >
                Full Savings Reset
              </button>
            </div>

            <div className="flex flex-col justify-between gap-3 rounded-lg border border-[var(--danger)] bg-[var(--card)] p-3.5">
              <div>
                <h3 className="text-[13px] font-bold text-[var(--danger)]">
                  Reset Everything
                </h3>
                <p className="mt-1 text-[11px] text-[var(--text-secondary)]">
                  Nuclear option. Wipes all expenses, budget, savings, XP, and
                  level.
                </p>
              </div>
              <button
                type="button"
                onClick={() =>
                  confirmAndRun(
                    'This will wipe ALL data — expenses, budget, savings, and XP. No undo. Really?',
                    'Full app reset done. Fresh slate.',
                    onFullReset
                  )
                }
                className="w-fit cursor-pointer rounded-lg bg-[var(--danger)] px-4 py-2 text-[13px] font-bold text-white transition hover:brightness-110"
              >
                FULL APP RESET
              </button>
            </div>
          </div>

          <p className="text-[11px] text-[var(--text-secondary)]">
            All resets auto-save immediately.
          </p>
        </section>
      )}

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
