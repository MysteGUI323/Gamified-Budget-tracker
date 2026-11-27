import test from 'node:test';
import assert from 'node:assert/strict';
import { DEFAULT_STATE } from './store';
import {
  buildBudgetContextSummary,
  extractGroundingSources,
  parseMarkdownBlocks,
  sanitizeSourceUrl,
} from './advisor';

test('buildBudgetContextSummary summarizes period spending, categories, and Advanced split', () => {
  const now = new Date(2026, 10, 26); // Nov 26, 2026
  const summary = buildBudgetContextSummary(
    {
      ...DEFAULT_STATE,
      budgetPeriod: 'Monthly',
      monthlyBudget: 6000,
      needsPercent: 60,
      trackingMode: 'Advanced',
      currentSavings: 500,
      savingsGoal: 1000,
      level: 2,
      totalXP: 150,
      expenses: [
        {
          id: '1',
          description: 'Groceries',
          amount: 1200,
          category: 'Food',
          date: '2026-11-25',
          needWant: 'Need',
        },
        {
          id: '2',
          description: 'Movie',
          amount: 350,
          category: 'Entertainment',
          date: '2026-11-24',
          needWant: 'Want',
        },
        {
          id: '3',
          description: 'Last month rent',
          amount: 4000,
          category: 'Other',
          date: '2026-10-15',
          needWant: 'Need',
        },
      ],
    },
    now
  );

  assert.match(summary, /Budget Period: Monthly \(Advanced mode\)/);
  assert.match(summary, /Spent in Current Period: ₱1550\.00 across 2 expense\(s\)/);
  assert.match(summary, /Remaining Budget: ₱3650\.00/);
  assert.match(summary, /Food: ₱1200\.00, Entertainment: ₱350\.00/);
  assert.match(summary, /Needs\/Wants Target Split: 60% Needs \/ 40% Wants/);
  assert.match(summary, /Actual Needs Spent: ₱1200\.00 \| Actual Wants Spent: ₱350\.00/);
  assert.match(summary, /Savings Progress: ₱500\.00 saved of ₱1000\.00 goal \(50%\)/);
  assert.match(summary, /Level 2 \(Budget Apprentice\)/);
});

test('sanitizeSourceUrl and extractGroundingSources allow only http/https and deduplicate', () => {
  assert.equal(sanitizeSourceUrl('https://example.com/tips'), 'https://example.com/tips');
  assert.equal(sanitizeSourceUrl('http://bsp.gov.ph/rates'), 'http://bsp.gov.ph/rates');
  assert.equal(sanitizeSourceUrl('javascript:alert(1)'), null);
  assert.equal(sanitizeSourceUrl('data:text/html,hi'), null);
  assert.equal(sanitizeSourceUrl('not-a-url'), null);

  const sources = extractGroundingSources([
    { web: { uri: 'https://example.com/a', title: 'Example A' } },
    { web: { uri: 'https://example.com/a', title: 'Duplicate A' } },
    { web: { uri: 'javascript:alert(1)', title: 'Bad Link' } },
    { web: { uri: 'https://bsp.gov.ph', title: '' } },
  ]);

  assert.deepEqual(sources, [
    { title: 'Example A', uri: 'https://example.com/a' },
    { title: 'bsp.gov.ph', uri: 'https://bsp.gov.ph/' },
  ]);
});

test('parseMarkdownBlocks parses headings, lists, bold, code, and safe links', () => {
  const md = [
    '## Weekly Plan',
    'Stay under **₱200** per day using `Food` prep.',
    '- Pack lunch [Guide](https://example.com/lunch)',
    '- Skip [Bad](javascript:void(0)) links',
    '1. Save ₱50 every Monday',
  ].join('\n');

  const blocks = parseMarkdownBlocks(md);
  assert.equal(blocks.length, 4);
  assert.equal(blocks[0].type, 'heading');
  assert.equal(blocks[1].type, 'paragraph');
  assert.equal(blocks[2].type, 'ul');
  assert.equal(blocks[3].type, 'ol');

  if (blocks[2].type === 'ul') {
    const firstItem = blocks[2].items[0];
    assert.ok(
      firstItem.some(
        (t) => t.type === 'link' && t.href === 'https://example.com/lunch'
      )
    );
    const secondItem = blocks[2].items[1];
    assert.ok(!secondItem.some((t) => t.type === 'link'));
  }
});
