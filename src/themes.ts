import type { ExpenseCategory, ThemeName } from './types';

export const THEME_OPTIONS: ThemeName[] = [
  'Dark',
  'Dark AMOLED',
  'Light',
  'Midnight Blue',
  'Forest Green',
  'Warm Sunset',
];

export const CATEGORY_COLORS: Record<ExpenseCategory, string> = {
  Food: 'rgb(255, 149, 0)',
  Transport: 'rgb(0, 122, 255)',
  School: 'rgb(52, 199, 89)',
  Entertainment: 'rgb(175, 82, 222)',
  Health: 'rgb(255, 59, 48)',
  Shopping: 'rgb(255, 204, 0)',
  Other: 'rgb(130, 130, 152)',
};

export const CATEGORY_ICONS: Record<ExpenseCategory, string> = {
  Food: '🍜',
  Transport: '🚌',
  School: '📚',
  Entertainment: '🎮',
  Health: '💊',
  Shopping: '🛍️',
  Other: '📁',
};
