package com.studentbudget.tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.BudgetStatCard
import com.studentbudget.tracker.ui.components.ConfirmVariant
import com.studentbudget.tracker.ui.components.DailySpendingLineChart
import com.studentbudget.tracker.ui.components.ExpenseEditorDialog
import com.studentbudget.tracker.ui.components.ExpenseListItem
import com.studentbudget.tracker.ui.components.SectionHeader
import com.studentbudget.tracker.ui.components.SegmentedToggle
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.components.budgetTextFieldColors
import com.studentbudget.tracker.ui.components.onColorFor
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

private enum class ExpensesView(val label: String) {
    LIST("📋 List"),
    INSIGHTS("📊 Insights")
}

private enum class SortKey(val label: String) {
    DATE("Date"),
    AMOUNT("Amount"),
    CATEGORY("Category"),
    NEED_WANT("Type"),
    DESCRIPTION("Name")
}

@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    isWideScreen: Boolean,
    onAddExpense: (String, Double, ExpenseCategory, NeedWant) -> Unit,
    onUpdateExpense: (Expense, String, Double, ExpenseCategory, NeedWant) -> Unit,
    onRemoveExpense: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var view by remember { mutableStateOf(ExpensesView.LIST) }

    Column(modifier = modifier.fillMaxSize()) {
        SegmentedToggle(
            options = ExpensesView.entries.toList(),
            selected = view,
            label = { it.label },
            onSelect = { view = it },
            testTagPrefix = "expenses_view",
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
        )
        when (view) {
            ExpensesView.LIST -> ExpenseListView(
                expenses = expenses,
                onAddExpense = onAddExpense,
                onUpdateExpense = onUpdateExpense,
                onRemoveExpense = onRemoveExpense
            )
            ExpensesView.INSIGHTS -> InsightsView(
                expenses = expenses,
                isWideScreen = isWideScreen,
                onClearAll = onClearAll
            )
        }
    }
}

@Composable
private fun ExpenseListView(
    expenses: List<Expense>,
    onAddExpense: (String, Double, ExpenseCategory, NeedWant) -> Unit,
    onUpdateExpense: (Expense, String, Double, ExpenseCategory, NeedWant) -> Unit,
    onRemoveExpense: (String) -> Unit
) {
    val colors = BudgetTheme.colors
    var searchText by remember { mutableStateOf("") }
    var filterCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var sortKey by remember { mutableStateOf(SortKey.DATE) }
    var sortAscending by remember { mutableStateOf(false) }

    var editorOpen by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var pendingDelete by remember { mutableStateOf<Expense?>(null) }

    fun onSortTap(key: SortKey) {
        if (sortKey == key) {
            sortAscending = !sortAscending
        } else {
            sortKey = key
            sortAscending = !(key == SortKey.DATE || key == SortKey.AMOUNT)
        }
    }

    val visibleExpenses = remember(expenses, searchText, filterCategory, sortKey, sortAscending) {
        val q = searchText.trim().lowercase()
        val filtered = expenses.withIndex().filter { (_, e) ->
            (q.isEmpty() || e.description.lowercase().contains(q)) &&
                (filterCategory == null || e.category == filterCategory)
        }
        val comparator = Comparator<IndexedValue<Expense>> { a, b ->
            val cmp = when (sortKey) {
                SortKey.DATE -> a.value.date.compareTo(b.value.date).let { if (it != 0) it else a.index.compareTo(b.index) }
                SortKey.AMOUNT -> a.value.amount.compareTo(b.value.amount)
                SortKey.CATEGORY -> a.value.category.displayName.compareTo(b.value.category.displayName)
                SortKey.NEED_WANT -> a.value.needWant.label.compareTo(b.value.needWant.label)
                SortKey.DESCRIPTION -> a.value.description.compareTo(b.value.description, ignoreCase = true)
            }
            if (sortAscending) cmp else -cmp
        }
        filtered.sortedWith(comparator).map { it.value }
    }
    val visibleTotal = remember(visibleExpenses) { visibleExpenses.sumOf { it.amount } }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("expense_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "search") {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = { Text("Search expenses", color = colors.textSecondary) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = colors.textSecondary)
                    },
                    trailingIcon = if (searchText.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchText = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search", tint = colors.textSecondary)
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    colors = budgetTextFieldColors(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_search_input")
                )
            }

            item(key = "category_filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    item {
                        ExpenseFilterChip(
                            label = "All",
                            selected = filterCategory == null,
                            onClick = { filterCategory = null },
                            testTag = "expense_filter_all"
                        )
                    }
                    items(ExpenseCategory.entries.toList()) { cat ->
                        ExpenseFilterChip(
                            label = "${cat.emoji} ${cat.displayName}",
                            selected = filterCategory == cat,
                            onClick = { filterCategory = if (filterCategory == cat) null else cat },
                            testTag = "expense_filter_${cat.name.lowercase()}"
                        )
                    }
                }
            }

            item(key = "sort") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Text(
                            text = "Sort:",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(top = 14.dp, end = 2.dp)
                        )
                    }
                    items(SortKey.entries.toList()) { key ->
                        val selected = sortKey == key
                        val arrow = if (!selected) "" else if (sortAscending) " ↑" else " ↓"
                        ExpenseFilterChip(
                            label = key.label + arrow,
                            selected = selected,
                            onClick = { onSortTap(key) },
                            testTag = "sort_${key.name.lowercase()}"
                        )
                    }
                }
            }

            item(key = "summary") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (visibleExpenses.size < expenses.size) {
                            "${visibleExpenses.size} of ${expenses.size} expenses"
                        } else {
                            "${expenses.size} expenses"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = BudgetLogic.formatPeso(visibleTotal),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = colors.accent,
                        modifier = Modifier.testTag("expense_total_text")
                    )
                }
            }

            if (visibleExpenses.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = if (expenses.isEmpty()) {
                            "No expenses yet.\nTap \"Add\" to log your first one."
                        } else {
                            "No expenses match your search."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    )
                }
            } else {
                items(visibleExpenses, key = { it.id }) { expense ->
                    ExpenseListItem(
                        expense = expense,
                        onClick = {
                            editingExpense = expense
                            editorOpen = true
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                    )
                }
                item(key = "hint") {
                    Text(
                        text = "Tap an expense to edit or delete it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingExpense = null
                editorOpen = true
            },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("Add", fontWeight = FontWeight.Bold) },
            containerColor = colors.accent,
            contentColor = onColorFor(colors.accent),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_expense_button")
        )
    }

    ExpenseEditorDialog(
        open = editorOpen,
        editing = editingExpense,
        onDismiss = { editorOpen = false },
        onSave = { desc, amount, category, needWant ->
            val target = editingExpense
            if (target != null) {
                onUpdateExpense(target, desc, amount, category, needWant)
            } else {
                onAddExpense(desc, amount, category, needWant)
            }
            editorOpen = false
        },
        onDelete = {
            pendingDelete = editingExpense
            editorOpen = false
        }
    )

    BudgetConfirmDialog(
        open = pendingDelete != null,
        title = "Delete expense?",
        message = pendingDelete?.let {
            "\"${it.description}\" (${BudgetLogic.formatPeso(it.amount)}) will be removed."
        } ?: "",
        confirmLabel = "Delete",
        confirmVariant = ConfirmVariant.DANGER,
        onConfirm = {
            pendingDelete?.let { onRemoveExpense(it.id) }
            pendingDelete = null
        },
        onDismiss = { pendingDelete = null }
    )
}

@Composable
private fun ExpenseFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = BudgetTheme.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.card,
            labelColor = colors.textSecondary,
            selectedContainerColor = colors.accent,
            selectedLabelColor = onColorFor(colors.accent)
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.border,
            selectedBorderColor = colors.accent
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun InsightsView(
    expenses: List<Expense>,
    isWideScreen: Boolean,
    onClearAll: () -> Unit
) {
    val colors = BudgetTheme.colors
    var confirmClear by remember { mutableStateOf(false) }

    val grandTotal = remember(expenses) { expenses.sumOf { it.amount } }
    val categoryTotals = remember(expenses) {
        ExpenseCategory.entries
            .map { cat -> cat to expenses.filter { it.category == cat }.sumOf { it.amount } }
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }
    }
    val dailySpendingData = remember(expenses) { BudgetLogic.getDailySpendingLast30Days(expenses) }
    val last30Total = remember(dailySpendingData) { dailySpendingData.sumOf { it.total } }
    val needsTotal = remember(expenses) { expenses.filter { it.needWant == NeedWant.Need }.sumOf { it.amount } }
    val wantsTotal = grandTotal - needsTotal

    val statsSection: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BudgetStatCard(
                title = "All time",
                value = BudgetLogic.formatPeso(grandTotal),
                valueColor = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            BudgetStatCard(
                title = "Last 30 days",
                value = BudgetLogic.formatPeso(last30Total),
                valueColor = colors.accent,
                modifier = Modifier.weight(1f)
            )
            BudgetStatCard(
                title = "Avg / day",
                value = BudgetLogic.formatPeso(last30Total / 30.0),
                valueColor = colors.warning,
                modifier = Modifier.weight(1f)
            )
        }
    }

    val needsWantsSection: @Composable () -> Unit = {
        if (grandTotal > 0.0) {
            val needsPct = ((needsTotal / grandTotal) * 100.0).roundToInt()
            ThemedCard {
                Text(
                    text = "Needs vs wants",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.warning)
                ) {
                    if (needsPct > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(needsPct / 100f)
                                .background(colors.success)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row {
                    Text(
                        text = "✅ Needs $needsPct% • ${BudgetLogic.formatPeso(needsTotal)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.success,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "🛍 Wants ${100 - needsPct}% • ${BudgetLogic.formatPeso(wantsTotal)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.warning
                    )
                }
            }
        }
    }

    val breakdownSection: @Composable () -> Unit = {
        SectionHeader(title = "By category")
        ThemedCard {
            if (categoryTotals.isEmpty()) {
                Text(
                    text = "No category data yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    categoryTotals.forEach { (category, total) ->
                        val pct = if (grandTotal > 0.0) ((total / grandTotal) * 100.0).roundToInt() else 0
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${category.emoji} ${category.displayName}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${BudgetLogic.formatPeso(total)} · $pct%",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.cardAlt)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                        .clip(RoundedCornerShape(50))
                                        .background(category.color)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val clearButton: @Composable () -> Unit = {
        OutlinedButton(
            onClick = { confirmClear = true },
            enabled = expenses.isNotEmpty(),
            border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("clear_all_history_button")
        ) {
            Text("🗑  Clear all expense history")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isWideScreen) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    modifier = Modifier.weight(1.2f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    statsSection()
                    DailySpendingLineChart(points = dailySpendingData)
                    needsWantsSection()
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    breakdownSection()
                    clearButton()
                }
            }
        } else {
            statsSection()
            DailySpendingLineChart(points = dailySpendingData)
            needsWantsSection()
            breakdownSection()
            clearButton()
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    BudgetConfirmDialog(
        open = confirmClear,
        title = "Clear all expenses?",
        message = "This deletes ALL expense history and can't be undone.",
        confirmLabel = "Clear all",
        confirmVariant = ConfirmVariant.DANGER,
        onConfirm = {
            onClearAll()
            confirmClear = false
        },
        onDismiss = { confirmClear = false }
    )
}
