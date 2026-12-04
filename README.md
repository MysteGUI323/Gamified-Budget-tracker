# 💸 Student Budget Tracker (Android)

A native Android budgeting app built with **Kotlin & Jetpack Compose** for students to track expenses, manage prorated budgets, build saving habits with a gamified XP and ranking system, and chat with an AI Budget Advisor powered by **Firebase AI Logic (Gemini)**.

## ✨ Features

- **Expense Tracking**: Log expenses with description, amount (₱), category, and **Need / Want** tags; live search and category filtering with real-time totals, plus tap-to-select and long-press/double-tap to edit or remove.
- **Budget Management**: Weekly, Monthly, or Yearly periods with prorated budget tracking, **Basic** and **Advanced** (Needs vs. Wants pools) modes, stat cards, and an interactive **Spending Breakdown** donut chart.
- **Savings & XP Gamification**: Overall savings goal progress, multiple named savings sub-goals with claiming, XP bar (+1 XP per ₱10 saved, min +5 XP on deposits of ₱10 or more), withdrawal XP penalties, and 10 Saver Ranks from *Broke Boy* to *Financial Legend*.
- **Expense History & Analytics**: Interactive 30-day daily spending line chart, sortable expense table, and per-category breakdown progress bars.
- **AI Budget Advisor**: Streaming Gemini chat grounded with optional Google Search, live budget snapshot injection, Markdown rendering, and structured JSON **Quick Check-In** tips via Firebase AI Logic & App Check.
- **Themes, Backup & Admin Tools**: 6 built-in themes (*Dark*, *Dark AMOLED*, *Light*, *Midnight Blue*, *Forest Green*, *Warm Sunset*), Desktop v2/v3 `.dat` save file export/import, and password-gated Admin Developer Tools (`Admin_Tools`), persisted locally with Room and DataStore.

## 🛠️ Build & Test

```bash
gradle assembleDebug
gradle :app:testDebugUnitTest
```
