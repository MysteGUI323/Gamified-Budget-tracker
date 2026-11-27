import React, { useEffect, useMemo, useRef, useState } from 'react';
import type { AppState, ChatMessage } from '../types';
import {
  buildBudgetContextSummary,
  sanitizeSourceUrl,
} from '../advisor';
import {
  formatPeso,
  getPeriodExpenses,
  getProratedBudget,
  getRankTitle,
} from '../store';
import { MarkdownText } from './MarkdownText';
import { ConfirmModal } from './ConfirmModal';

interface AdvisorViewProps {
  state: AppState;
  messages: ChatMessage[];
  onMessagesChange: React.Dispatch<React.SetStateAction<ChatMessage[]>>;
  onClearMessages: () => void;
}

interface QuickTipsResult {
  summary: string;
  tips: string[];
  model?: string;
}

const STARTER_PROMPTS = [
  'How am I doing on my current budget?',
  'How can I cut spending in my top category?',
  'Find current student discounts or affordable meal ideas in the Philippines',
  'How should I reach my savings goal faster?',
];

function createMessageId(): string {
  return `msg-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
}

function formatMessageTime(iso: string): string {
  try {
    return new Date(iso).toLocaleTimeString('en-US', {
      hour: 'numeric',
      minute: '2-digit',
    });
  } catch {
    return '';
  }
}

export const AdvisorView: React.FC<AdvisorViewProps> = ({
  state,
  messages,
  onMessagesChange,
  onClearMessages,
}) => {
  const [inputText, setInputText] = useState('');
  const [useSearch, setUseSearch] = useState(true);
  const [isSending, setIsSending] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [quickTips, setQuickTips] = useState<QuickTipsResult | null>(null);
  const [loadingTips, setLoadingTips] = useState(false);
  const [confirmClear, setConfirmClear] = useState(false);

  const threadEndRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    threadEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isSending]);

  const budgetSummary = useMemo(() => buildBudgetContextSummary(state), [state]);

  const snapshotMetrics = useMemo(() => {
    const prorated = getProratedBudget(state.monthlyBudget, state.budgetPeriod);
    const periodExpenses = getPeriodExpenses(state.expenses, state.budgetPeriod);
    const spent = periodExpenses.reduce((sum, e) => sum + e.amount, 0);
    const remaining = prorated - spent;
    const savingsPct =
      state.savingsGoal > 0
        ? Math.min(100, Math.round((state.currentSavings / state.savingsGoal) * 100))
        : 0;

    return {
      prorated,
      spent,
      remaining,
      savingsPct,
      rank: getRankTitle(state.level),
    };
  }, [state]);

  const sendMessage = async (rawText: string, replaceLastIfUser = false) => {
    const trimmed = rawText.trim();
    if (!trimmed || isSending) return;

    const userMsg: ChatMessage = {
      id: createMessageId(),
      role: 'user',
      text: trimmed,
      timestamp: new Date().toISOString(),
    };

    const baseMessages =
      replaceLastIfUser && messages[messages.length - 1]?.role === 'user'
        ? messages.slice(0, -1)
        : messages;
    const nextHistory = [...baseMessages, userMsg];
    onMessagesChange(nextHistory);
    setInputText('');
    setErrorMsg(null);
    setIsSending(true);

    try {
      const response = await fetch('/api/advisor/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          messages: nextHistory.map((m) => ({ role: m.role, text: m.text })),
          budgetContext: budgetSummary,
          useSearch,
        }),
      });

      const payload = (await response.json()) as {
        reply?: string;
        sources?: { title: string; uri: string }[];
        model?: string;
        searchUsed?: boolean;
        error?: string;
      };

      if (!response.ok || !payload.reply) {
        throw new Error(
          payload.error || 'Could not get a response from the Budget Advisor.'
        );
      }

      const validSources = Array.isArray(payload.sources)
        ? payload.sources.filter(
            (s) =>
              s &&
              typeof s.title === 'string' &&
              typeof s.uri === 'string' &&
              sanitizeSourceUrl(s.uri) !== null
          )
        : [];

      const assistantMsg: ChatMessage = {
        id: createMessageId(),
        role: 'assistant',
        text: payload.reply,
        timestamp: new Date().toISOString(),
        sources: validSources,
        modelUsed: payload.model,
        searchUsed: payload.searchUsed,
      };

      onMessagesChange((prev) => [...prev, assistantMsg]);
    } catch (err) {
      const msg =
        err instanceof Error
          ? err.message
          : 'Unable to reach the Budget Advisor right now.';
      setErrorMsg(msg);
    } finally {
      setIsSending(false);
    }
  };

  const handleFetchQuickTips = async () => {
    if (loadingTips) return;
    setLoadingTips(true);
    setErrorMsg(null);

    try {
      const response = await fetch('/api/advisor/quick-tips', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ budgetContext: budgetSummary }),
      });

      const payload = (await response.json()) as {
        summary?: string;
        tips?: string[];
        model?: string;
        error?: string;
      };

      if (!response.ok || !Array.isArray(payload.tips)) {
        throw new Error(
          payload.error || 'Could not generate quick budget tips.'
        );
      }

      setQuickTips({
        summary: payload.summary ?? '',
        tips: payload.tips,
        model: payload.model,
      });
    } catch (err) {
      const msg =
        err instanceof Error ? err.message : 'Could not load quick budget tips.';
      setErrorMsg(msg);
    } finally {
      setLoadingTips(false);
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    void sendMessage(inputText);
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      void sendMessage(inputText);
    }
  };

  return (
    <div className="flex flex-col gap-3">
      {/* Header Bar */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="text-[15px] font-bold text-[var(--text-primary)]">
            💬 AI Budget Advisor
          </h2>
          <p className="text-xs text-[var(--text-secondary)]">
            Personalized student budgeting advice grounded with live Google Search when needed
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            aria-pressed={useSearch}
            onClick={() => setUseSearch((v) => !v)}
            className={`cursor-pointer rounded-lg border px-3 py-1.5 text-xs font-bold transition ${
              useSearch
                ? 'border-[var(--accent)] bg-[var(--accent)]/15 text-[var(--accent)]'
                : 'border-[var(--border)] bg-[var(--card)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
            }`}
          >
            🔍 Web Search: {useSearch ? 'ON' : 'OFF'}
          </button>

          <button
            type="button"
            disabled={loadingTips}
            onClick={() => void handleFetchQuickTips()}
            className="cursor-pointer rounded-lg bg-[var(--accent)] px-3.5 py-1.5 text-xs font-bold text-white transition hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loadingTips ? '⏳ Checking...' : '⚡ Quick Check-In'}
          </button>

          <button
            type="button"
            disabled={messages.length === 0}
            onClick={() => setConfirmClear(true)}
            className="cursor-pointer rounded-lg border border-[var(--border)] bg-[var(--card)] px-3 py-1.5 text-xs font-bold text-[var(--text-primary)] transition hover:border-[var(--danger)] hover:text-[var(--danger)] disabled:cursor-not-allowed disabled:text-[var(--text-secondary)] disabled:opacity-45"
          >
            🗑 Clear Chat
          </button>
        </div>
      </div>

      {/* Live Context Snapshot Strip */}
      <section
        aria-label="Live budget context shared with advisor"
        className="grid grid-cols-2 gap-2 rounded-lg border border-[var(--border)] bg-[var(--card)] p-3 sm:grid-cols-4"
      >
        <div className="flex flex-col">
          <span className="text-[11px] font-semibold text-[var(--text-secondary)]">
            {state.budgetPeriod} Budget
          </span>
          <span className="text-sm font-bold text-[var(--text-primary)]">
            {formatPeso(snapshotMetrics.prorated)}
          </span>
        </div>
        <div className="flex flex-col">
          <span className="text-[11px] font-semibold text-[var(--text-secondary)]">
            Remaining
          </span>
          <span
            className={`text-sm font-bold ${
              snapshotMetrics.remaining >= 0
                ? 'text-[var(--success)]'
                : 'text-[var(--danger)]'
            }`}
          >
            {formatPeso(snapshotMetrics.remaining)}
          </span>
        </div>
        <div className="flex flex-col">
          <span className="text-[11px] font-semibold text-[var(--text-secondary)]">
            Savings Progress
          </span>
          <span className="text-sm font-bold text-[var(--accent)]">
            {formatPeso(state.currentSavings)} ({snapshotMetrics.savingsPct}%)
          </span>
        </div>
        <div className="flex flex-col">
          <span className="text-[11px] font-semibold text-[var(--text-secondary)]">
            Current Rank
          </span>
          <span className="text-sm font-bold text-[var(--warning)]">
            Lv.{state.level} · {snapshotMetrics.rank}
          </span>
        </div>
      </section>

      {/* Fast Quick Check-In Card */}
      {quickTips && (
        <section
          data-testid="quick-tips-card"
          className="rounded-lg border border-[var(--accent)] bg-[var(--card)] p-3.5"
        >
          <div className="mb-1.5 flex items-center justify-between gap-2">
            <h3 className="text-xs font-bold uppercase tracking-wide text-[var(--accent)]">
              ⚡ Quick Budget Check-In
            </h3>
            <button
              type="button"
              aria-label="Dismiss quick check-in"
              onClick={() => setQuickTips(null)}
              className="cursor-pointer text-xs font-semibold text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
            >
              ✕ Dismiss
            </button>
          </div>
          {quickTips.summary && (
            <p className="mb-2 text-[13px] font-semibold text-[var(--text-primary)]">
              {quickTips.summary}
            </p>
          )}
          <ul className="list-disc space-y-1 pl-5 text-[13px] text-[var(--text-secondary)]">
            {quickTips.tips.map((tip, i) => (
              <li key={i} className="text-[var(--text-primary)]">
                {tip}
              </li>
            ))}
          </ul>
        </section>
      )}

      {/* Scrollable Chat Thread */}
      <section className="flex flex-col overflow-hidden rounded-lg border border-[var(--border)] bg-[var(--card)]">
        <div
          role="log"
          aria-label="Advisor conversation"
          aria-live="polite"
          data-testid="advisor-thread"
          className="flex h-[380px] flex-col gap-3 overflow-y-auto p-4"
        >
          {messages.length === 0 ? (
            <div className="my-auto flex flex-col items-center gap-3 text-center">
              <div className="rounded-full border border-[var(--border)] bg-[var(--bg)] px-3.5 py-2 text-2xl">
                🎓
              </div>
              <div className="max-w-md space-y-1">
                <h3 className="text-[15px] font-bold text-[var(--text-primary)]">
                  Ask your Student Budget Advisor
                </h3>
                <p className="text-xs leading-relaxed text-[var(--text-secondary)]">
                  Ask for spending reviews, daily allowance tips, saving strategies, or live web-grounded info like student discounts and budget meal ideas.
                </p>
              </div>
              <div className="mt-1 flex max-w-2xl flex-wrap justify-center gap-2">
                {STARTER_PROMPTS.map((prompt) => (
                  <button
                    key={prompt}
                    type="button"
                    disabled={isSending}
                    onClick={() => void sendMessage(prompt)}
                    className="cursor-pointer rounded-lg border border-[var(--border)] bg-[var(--bg)] px-3 py-1.5 text-xs font-medium text-[var(--text-primary)] transition hover:border-[var(--accent)] hover:text-[var(--accent)] disabled:opacity-50"
                  >
                    {prompt}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            messages.map((msg) => {
              const isUser = msg.role === 'user';
              return (
                <div
                  key={msg.id}
                  data-role={msg.role}
                  className={`flex flex-col gap-1 ${
                    isUser ? 'items-end' : 'items-start'
                  }`}
                >
                  <div className="flex items-center gap-2 px-1 text-[11px] text-[var(--text-secondary)]">
                    <span className="font-bold">
                      {isUser ? 'You' : 'Budget Advisor'}
                    </span>
                    {!isUser && msg.searchUsed && (
                      <span className="rounded bg-[var(--accent)]/15 px-1.5 py-0.5 text-[10px] font-semibold text-[var(--accent)]">
                        Search-grounded
                      </span>
                    )}
                    <span>{formatMessageTime(msg.timestamp)}</span>
                  </div>

                  <div
                    className={`max-w-[85%] rounded-xl px-3.5 py-2.5 ${
                      isUser
                        ? 'bg-[var(--accent)] text-white'
                        : 'border border-[var(--border)] bg-[var(--bg)] text-[var(--text-primary)]'
                    }`}
                  >
                    {isUser ? (
                      <p className="whitespace-pre-wrap text-[13.5px] leading-relaxed">
                        {msg.text}
                      </p>
                    ) : (
                      <MarkdownText content={msg.text} />
                    )}

                    {!isUser && msg.sources && msg.sources.length > 0 && (
                      <div className="mt-2.5 border-t border-[var(--border)]/60 pt-2">
                        <div className="mb-1 text-[11px] font-bold text-[var(--text-secondary)]">
                          Web Sources:
                        </div>
                        <div className="flex flex-wrap gap-1.5">
                          {msg.sources.map((src) => (
                            <a
                              key={src.uri}
                              href={src.uri}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="inline-flex items-center gap-1 rounded border border-[var(--border)] bg-[var(--card)] px-2 py-0.5 text-[11px] text-[var(--accent)] transition hover:border-[var(--accent)]"
                            >
                              <span>↗</span>
                              <span className="max-w-[200px] truncate">
                                {src.title}
                              </span>
                            </a>
                          ))}
                        </div>
                      </div>
                    )}
                  </div>
                </div>
              );
            })
          )}

          {isSending && (
            <div className="flex flex-col items-start gap-1">
              <span className="px-1 text-[11px] font-bold text-[var(--text-secondary)]">
                Budget Advisor
              </span>
              <div className="rounded-xl border border-[var(--border)] bg-[var(--bg)] px-3.5 py-2.5 text-xs text-[var(--text-secondary)]">
                Thinking{useSearch ? ' & checking Google Search' : ''}...
              </div>
            </div>
          )}

          <div ref={threadEndRef} />
        </div>

        {/* Inline Error Banner */}
        {errorMsg && (
          <div
            role="alert"
            className="flex flex-wrap items-center justify-between gap-2 border-t border-[var(--danger)]/40 bg-[var(--danger)]/15 px-4 py-2 text-xs font-medium text-[var(--danger)]"
          >
            <span>{errorMsg}</span>
            <div className="flex items-center gap-3">
              {messages.length > 0 &&
                messages[messages.length - 1].role === 'user' && (
                  <button
                    type="button"
                    disabled={isSending}
                    onClick={() => {
                      const lastText = messages[messages.length - 1].text;
                      void sendMessage(lastText, true);
                    }}
                    className="cursor-pointer font-bold underline hover:brightness-110 disabled:opacity-50"
                  >
                    Retry
                  </button>
                )}
              <button
                type="button"
                aria-label="Dismiss error"
                onClick={() => setErrorMsg(null)}
                className="cursor-pointer font-bold hover:underline"
              >
                Dismiss
              </button>
            </div>
          </div>
        )}

        {/* Message Input Bar */}
        <form
          onSubmit={handleSubmit}
          className="flex items-end gap-2 border-t border-[var(--border)] bg-[var(--card-alt)] p-3"
        >
          <div className="flex flex-1 flex-col gap-1">
            <label htmlFor="advisor-input" className="sr-only">
              Ask for budget or savings advice
            </label>
            <textarea
              id="advisor-input"
              rows={2}
              value={inputText}
              onChange={(e) => setInputText(e.target.value)}
              onKeyDown={handleKeyDown}
              placeholder="Ask about your spending, saving goals, or current student deals... (Enter to send)"
              className="w-full resize-none rounded-lg border border-[var(--border)] bg-[var(--input)] px-3 py-2 text-[13px] text-[var(--text-primary)] placeholder:text-[var(--text-secondary)] focus:border-[var(--accent)] focus:outline-none"
            />
          </div>
          <button
            type="submit"
            disabled={isSending || !inputText.trim()}
            className="cursor-pointer rounded-lg bg-[var(--accent)] px-4 py-2.5 text-[13px] font-bold text-white transition hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {isSending ? 'Sending...' : 'Send'}
          </button>
        </form>
      </section>

      {/* Quick Prompt Chips when conversation already started */}
      {messages.length > 0 && (
        <div className="flex flex-wrap items-center gap-1.5">
          <span className="text-[11px] font-semibold text-[var(--text-secondary)]">
            Try asking:
          </span>
          {STARTER_PROMPTS.map((prompt) => (
            <button
              key={prompt}
              type="button"
              disabled={isSending}
              onClick={() => void sendMessage(prompt)}
              className="cursor-pointer rounded border border-[var(--border)] bg-[var(--card)] px-2.5 py-1 text-[11px] text-[var(--text-secondary)] transition hover:border-[var(--accent)] hover:text-[var(--text-primary)] disabled:opacity-50"
            >
              {prompt}
            </button>
          ))}
        </div>
      )}

      <ConfirmModal
        open={confirmClear}
        title="Clear conversation?"
        message="Clear all advisor chat messages? Your budget and expense data will not be affected."
        confirmLabel="Clear Chat"
        confirmVariant="danger"
        onConfirm={() => {
          onClearMessages();
          setConfirmClear(false);
        }}
        onCancel={() => setConfirmClear(false)}
      />
    </div>
  );
};
