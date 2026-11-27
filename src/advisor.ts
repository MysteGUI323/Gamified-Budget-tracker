import { CATEGORIES, type AppState, type ChatMessage, type GroundingSource } from './types';
import {
  formatPeso,
  getDailyAllowance,
  getPeriodExpenses,
  getProratedBudget,
  getRankTitle,
} from './store';

export const CHAT_STORAGE_KEY = 'student_budget_tracker_chat_v1';

export function loadChatHistory(): ChatMessage[] {
  try {
    const raw = localStorage.getItem(CHAT_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed.filter(
      (item): item is ChatMessage =>
        Boolean(item) &&
        typeof item.id === 'string' &&
        (item.role === 'user' || item.role === 'assistant') &&
        typeof item.text === 'string' &&
        typeof item.timestamp === 'string'
    );
  } catch {
    return [];
  }
}

export function saveChatHistory(messages: ChatMessage[]): void {
  try {
    localStorage.setItem(CHAT_STORAGE_KEY, JSON.stringify(messages.slice(-50)));
  } catch {
    // ignore storage quota failures
  }
}

export function clearChatHistory(): void {
  try {
    localStorage.removeItem(CHAT_STORAGE_KEY);
  } catch {
    // ignore
  }
}

export function sanitizeSourceUrl(rawUrl: string): string | null {
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
      return parsed.href;
    }
    return null;
  } catch {
    return null;
  }
}

export function extractGroundingSources(chunks: unknown): GroundingSource[] {
  if (!Array.isArray(chunks)) return [];
  const seen = new Set<string>();
  const sources: GroundingSource[] = [];

  for (const chunk of chunks) {
    if (!chunk || typeof chunk !== 'object') continue;
    const web = (chunk as { web?: { uri?: unknown; title?: unknown } }).web;
    if (!web || typeof web.uri !== 'string') continue;
    const safeUri = sanitizeSourceUrl(web.uri);
    if (!safeUri || seen.has(safeUri)) continue;
    seen.add(safeUri);

    const rawTitle =
      typeof web.title === 'string' && web.title.trim()
        ? web.title.trim()
        : new URL(safeUri).hostname;

    sources.push({
      title: rawTitle,
      uri: safeUri,
    });
    if (sources.length >= 6) break;
  }

  return sources;
}

export function buildBudgetContextSummary(
  state: AppState,
  now: Date = new Date()
): string {
  const proratedBudget = getProratedBudget(
    state.monthlyBudget,
    state.budgetPeriod,
    now
  );
  const periodExpenses = getPeriodExpenses(
    state.expenses,
    state.budgetPeriod,
    now
  );
  const spent = periodExpenses.reduce((sum, e) => sum + e.amount, 0);
  const remaining = proratedBudget - spent;
  const dailyAllowance = getDailyAllowance(
    proratedBudget,
    spent,
    state.budgetPeriod,
    now
  );

  const categoryTotals = CATEGORIES.map((cat) => ({
    category: cat,
    total: periodExpenses
      .filter((e) => e.category === cat)
      .reduce((sum, e) => sum + e.amount, 0),
  }))
    .filter((c) => c.total > 0)
    .sort((a, b) => b.total - a.total);

  const topCategoriesText =
    categoryTotals.length > 0
      ? categoryTotals
          .slice(0, 4)
          .map((c) => `${c.category}: ${formatPeso(c.total)}`)
          .join(', ')
      : 'None yet';

  const needsSpent = periodExpenses
    .filter((e) => e.needWant === 'Need')
    .reduce((sum, e) => sum + e.amount, 0);
  const wantsSpent = periodExpenses
    .filter((e) => e.needWant === 'Want')
    .reduce((sum, e) => sum + e.amount, 0);
  const savingsPct =
    state.savingsGoal > 0
      ? Math.round((state.currentSavings / state.savingsGoal) * 100)
      : 0;
  const activeGoals = state.savingsGoals.filter((g) => !g.achieved).length;
  const achievedGoals = state.savingsGoals.filter((g) => g.achieved).length;

  const lines = [
    `Budget Period: ${state.budgetPeriod} (${state.trackingMode} mode)`,
    `Period Budget Target: ${formatPeso(proratedBudget)} (Monthly base: ${formatPeso(state.monthlyBudget)})`,
    `Spent in Current Period: ${formatPeso(spent)} across ${periodExpenses.length} expense(s)`,
    remaining >= 0
      ? `Remaining Budget: ${formatPeso(remaining)} (~${formatPeso(dailyAllowance)}/day left)`
      : `Overspent by: ${formatPeso(Math.abs(remaining))}`,
    `Top Categories This Period: ${topCategoriesText}`,
  ];

  if (state.trackingMode === 'Advanced') {
    const wantsPercent = 100 - state.needsPercent;
    lines.push(
      `Needs/Wants Target Split: ${state.needsPercent}% Needs / ${wantsPercent}% Wants`,
      `Actual Needs Spent: ${formatPeso(needsSpent)} | Actual Wants Spent: ${formatPeso(wantsSpent)}`
    );
  }

  lines.push(
    `Savings Progress: ${formatPeso(state.currentSavings)} saved of ${formatPeso(state.savingsGoal)} goal (${savingsPct}%)`,
    `Savings Sub-goals: ${activeGoals} active, ${achievedGoals} claimed`,
    `Gamification Rank: Level ${state.level} (${getRankTitle(state.level)}), ${state.totalXP} XP`
  );

  return lines.join('\n');
}

export type InlineToken =
  | { type: 'text'; value: string }
  | { type: 'bold'; value: string }
  | { type: 'code'; value: string }
  | { type: 'link'; label: string; href: string };

export type MarkdownBlock =
  | { type: 'heading'; level: 1 | 2 | 3; tokens: InlineToken[] }
  | { type: 'ul'; items: InlineToken[][] }
  | { type: 'ol'; items: InlineToken[][] }
  | { type: 'paragraph'; tokens: InlineToken[] };

export function parseInlineTokens(line: string): InlineToken[] {
  const tokens: InlineToken[] = [];
  const pattern = /(\*\*[^*]+\*\*|`[^`]+`|\[[^\]]+\]\([^)]+\))/g;
  let lastIndex = 0;
  let match: RegExpExecArray | null;

  while ((match = pattern.exec(line)) !== null) {
    if (match.index > lastIndex) {
      tokens.push({ type: 'text', value: line.slice(lastIndex, match.index) });
    }
    const raw = match[0];
    if (raw.startsWith('**') && raw.endsWith('**')) {
      tokens.push({ type: 'bold', value: raw.slice(2, -2) });
    } else if (raw.startsWith('`') && raw.endsWith('`')) {
      tokens.push({ type: 'code', value: raw.slice(1, -1) });
    } else if (raw.startsWith('[')) {
      const linkMatch = /^\[([^\]]+)\]\(([^)]+)\)$/.exec(raw);
      if (linkMatch) {
        const safeHref = sanitizeSourceUrl(linkMatch[2]);
        if (safeHref) {
          tokens.push({ type: 'link', label: linkMatch[1], href: safeHref });
        } else {
          tokens.push({ type: 'text', value: linkMatch[1] });
        }
      } else {
        tokens.push({ type: 'text', value: raw });
      }
    }
    lastIndex = pattern.lastIndex;
  }

  if (lastIndex < line.length) {
    tokens.push({ type: 'text', value: line.slice(lastIndex) });
  }

  return tokens.length > 0 ? tokens : [{ type: 'text', value: line }];
}

export function parseMarkdownBlocks(text: string): MarkdownBlock[] {
  const lines = text.replace(/\r\n/g, '\n').split('\n');
  const blocks: MarkdownBlock[] = [];
  let i = 0;

  while (i < lines.length) {
    const trimmed = lines[i].trim();
    if (!trimmed) {
      i += 1;
      continue;
    }

    const headingMatch = /^(#{1,3})\s+(.+)$/.exec(trimmed);
    if (headingMatch) {
      const level = Math.min(3, headingMatch[1].length) as 1 | 2 | 3;
      blocks.push({
        type: 'heading',
        level,
        tokens: parseInlineTokens(headingMatch[2]),
      });
      i += 1;
      continue;
    }

    if (/^[-*]\s+/.test(trimmed)) {
      const items: InlineToken[][] = [];
      while (i < lines.length && /^[-*]\s+/.test(lines[i].trim())) {
        items.push(parseInlineTokens(lines[i].trim().replace(/^[-*]\s+/, '')));
        i += 1;
      }
      blocks.push({ type: 'ul', items });
      continue;
    }

    if (/^\d+\.\s+/.test(trimmed)) {
      const items: InlineToken[][] = [];
      while (i < lines.length && /^\d+\.\s+/.test(lines[i].trim())) {
        items.push(parseInlineTokens(lines[i].trim().replace(/^\d+\.\s+/, '')));
        i += 1;
      }
      blocks.push({ type: 'ol', items });
      continue;
    }

    const paraLines: string[] = [];
    while (
      i < lines.length &&
      lines[i].trim() !== '' &&
      !/^(#{1,3})\s+/.test(lines[i].trim()) &&
      !/^[-*]\s+/.test(lines[i].trim()) &&
      !/^\d+\.\s+/.test(lines[i].trim())
    ) {
      paraLines.push(lines[i].trim());
      i += 1;
    }
    blocks.push({
      type: 'paragraph',
      tokens: parseInlineTokens(paraLines.join(' ')),
    });
  }

  return blocks;
}
