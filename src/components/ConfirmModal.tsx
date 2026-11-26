import React, { useEffect } from 'react';

interface ConfirmModalProps {
  open: boolean;
  title: string;
  message: string;
  confirmLabel?: string;
  confirmVariant?: 'danger' | 'success' | 'accent';
  infoOnly?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

export const ConfirmModal: React.FC<ConfirmModalProps> = ({
  open,
  title,
  message,
  confirmLabel = 'Yes',
  confirmVariant = 'accent',
  infoOnly = false,
  onConfirm,
  onCancel,
}) => {
  useEffect(() => {
    if (!open) return;
    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        if (infoOnly) onConfirm();
        else onCancel();
      }
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [open, infoOnly, onConfirm, onCancel]);

  if (!open) return null;

  const confirmBg =
    confirmVariant === 'danger'
      ? 'bg-[var(--danger)]'
      : confirmVariant === 'success'
        ? 'bg-[var(--success)]'
        : 'bg-[var(--accent)]';

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="confirm-modal-title"
    >
      <div className="w-full max-w-md rounded-xl border border-[var(--border)] bg-[var(--card)] p-5 shadow-2xl">
        <h3
          id="confirm-modal-title"
          className="text-base font-bold text-[var(--text-primary)]"
        >
          {title}
        </h3>
        <p className="mt-2 text-sm text-[var(--text-secondary)]">{message}</p>
        <div className="mt-5 flex justify-end gap-2">
          {!infoOnly && (
            <button
              type="button"
              onClick={onCancel}
              className="cursor-pointer rounded-lg border border-[var(--border)] bg-[var(--input)] px-4 py-2 text-sm font-semibold text-[var(--text-primary)] transition hover:brightness-110"
            >
              No
            </button>
          )}
          <button
            type="button"
            onClick={onConfirm}
            className={`cursor-pointer rounded-lg px-4 py-2 text-sm font-bold text-white transition hover:brightness-110 ${confirmBg}`}
          >
            {infoOnly ? 'OK' : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
};
