# 💸 Student Budget Tracker (Android)

A native Android budgeting app built with **Kotlin & Jetpack Compose** for students to track expenses, manage prorated budgets, build saving habits with a gamified XP and ranking system, and chat with an AI Budget Advisor powered by **Firebase AI Logic (Gemini)**.

## ✨ Features

- **Home Dashboard**: Player card with level, rank and XP bar, today's safe-to-spend amount, prorated budget progress, Needs / Wants pools, recent expenses and a spending breakdown. Edit the budget from a bottom sheet.
- **Expense Tracking**: Log expenses with description, amount (₱), category, and **Need / Want** tags; search, category filters and sorting, tap any expense to edit or delete it.
- **Budget Management**: Weekly, Monthly, or Yearly periods with prorated budget tracking (real month and year lengths), plus **Basic** and **Advanced** (Needs vs. Wants pools) modes.
- **Savings & XP Gamification**: Savings goal progress, named sub-goals you can claim, XP bar (+1 XP per ₱10 saved, min +5 XP on deposits of ₱10 or more), withdrawal XP penalties, a Rank Road of 10 Saver Ranks from *Broke Boy* to *Financial Legend*, and a level-up celebration. Your level is always visible in the top bar.
- **Streaks & Achievements**: A daily logging streak on Home (with a "No spend today" button for days you spend nothing), plus 12 achievements (streaks, no-spend days, savings milestones, a budget-friendly week, claiming a goal) that award bonus XP once each.
- **Daily Reminder**: Optional evening notification (time is configurable) that only fires if you haven't logged anything that day.
- **GoTyme Sync**: With notification access granted, money moved in or out of a GoTyme GoalSave account is added to your savings automatically (with XP), with an Undo button on the confirmation and in Settings.
- **Home-screen Widget**: Shows today's safe-to-spend amount, your level and streak.
- **Insights**: 30-day daily spending chart, Needs vs Wants split and per-category breakdown, on the Expenses tab.
- **AI Budget Advisor**: Streaming Gemini chat grounded with optional Google Search, live budget snapshot injection, Markdown rendering, and structured JSON **Quick Check-In** tips via Firebase AI Logic & App Check.
- **Themes & Backup**: Dark, Dark AMOLED and Light themes, Desktop v2/v3 `.dat` save file export/import, and reset tools in debug builds only. Data is stored locally with Room and DataStore.

## 🛠️ Build & Test

```bash
gradle assembleDebug
gradle :app:testDebugUnitTest
```
