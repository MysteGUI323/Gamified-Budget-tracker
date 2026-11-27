package com.studentbudget.tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.ConfirmVariant
import com.studentbudget.tracker.ui.components.DailySpendingLineChart
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

private enum class SortKey(val label: String) {
    DATE("Date"),
    NEED_WANT("Type"),
    CATEGORY("Category"),
    DESCRIPTION("Description"),
    AMOUNT("Amount (₱)")
}

private enum class SortDir {
    ASC,
    DESC
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    expenses: List<Expense>,
    isWideScreen: Boolean,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    var confirmClear by remember { mutableStateOf(false) }
    var sortKey by remember { mutableStateOf(SortKey.DATE) }
    var sortDir by remember { mutableStateOf(SortDir.DESC) }

    fun onSortTap(key: SortKey) {
        if (sortKey == key) {
            sortDir = if (sortDir == SortDir.ASC) SortDir.DESC else SortDir.ASC
        } else {
            sortKey = key
            sortDir = if (key == SortKey.DATE || key == SortKey.AMOUNT) SortDir.DESC else SortDir.ASC
        }
    }

    val sortedExpenses = remember(expenses, sortKey, sortDir) {
        val comparator = Comparator<Expense> { a, b ->
            val cmp = when (sortKey) {
                SortKey.AMOUNT -> a.amount.compareTo(b.amount)
                SortKey.DATE -> a.date.compareTo(b.date)
                SortKey.NEED_WANT -> a.needWant.label.compareTo(b.needWant.label)
                SortKey.CATEGORY -> a.category.displayName.compareTo(b.category.displayName)
                SortKey.DESCRIPTION -> a.description.compareTo(b.description, ignoreCase = true)
            }
            if (sortDir == SortDir.ASC) cmp else -cmp
        }
        expenses.sortedWith(comparator)
    }

    val grandTotal = remember(expenses) { expenses.sumOf { it.amount } }
    val categoryTotals = remember(expenses) {
        ExpenseCategory.entries
            .map { cat -> cat to expenses.filter { it.category == cat }.sumOf { it.amount } }
            .filter { it.second > 0.0 }
    }
    val dailySpendingData = remember(expenses) {
        BudgetLogic.getDailySpendingLast30Days(expenses)
    }

    fun sortIndicator(key: SortKey): String {
        if (sortKey != key) return ""
        return if (sortDir == SortDir.ASC) " ↑" else " ↓"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "📊 Expense History & Summary",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { confirmClear = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.danger,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("clear_all_history_button")
            ) {
                Text("🗑 Clear All")
            }
        }

        // Daily Total Spending Line Chart
        DailySpendingLineChart(points = dailySpendingData)

        // Sort Chips for Mobile/Quick Sorting
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SortKey.entries.forEach { key ->
                val selected = sortKey == key
                FilterChip(
                    selected = selected,
                    onClick = { onSortTap(key) },
                    label = {
                        Text(
                            text = "${key.label}${sortIndicator(key)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accent,
                        selectedLabelColor = Color.White,
                        containerColor = colors.card,
                        labelColor = colors.textSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = colors.border,
                        selectedBorderColor = colors.accent
                    ),
                    modifier = Modifier.testTag("sort_${key.name.lowercase()}")
                )
            }
        }

        val tableSection: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.card,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        // Table Header
                        Row(
                            modifier = Modifier
                                .background(colors.accent)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Date${sortIndicator(SortKey.DATE)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0F172A),
                                modifier = Modifier
                                    .width(108.dp)
                                    .clickable { onSortTap(SortKey.DATE) }
                            )
                            Text(
                                text = "Type${sortIndicator(SortKey.NEED_WANT)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0F172A),
                                modifier = Modifier
                                    .width(68.dp)
                                    .clickable { onSortTap(SortKey.NEED_WANT) }
                            )
                            Text(
                                text = "Category${sortIndicator(SortKey.CATEGORY)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0F172A),
                                modifier = Modifier
                                    .width(110.dp)
                                    .clickable { onSortTap(SortKey.CATEGORY) }
                            )
                            Text(
                                text = "Description${sortIndicator(SortKey.DESCRIPTION)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0F172A),
                                modifier = Modifier
                                    .width(150.dp)
                                    .clickable { onSortTap(SortKey.DESCRIPTION) }
                            )
                            Text(
                                text = "Amount${sortIndicator(SortKey.AMOUNT)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF0F172A),
                                textAlign = TextAlign.End,
                                modifier = Modifier
                                    .width(96.dp)
                                    .clickable { onSortTap(SortKey.AMOUNT) }
                            )
                        }

                        if (sortedExpenses.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .width(532.dp)
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No expenses logged yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        } else {
                            sortedExpenses.forEachIndexed { idx, expense ->
                                val bg = if (idx % 2 == 0) colors.card else colors.cardAlt
                                val isNeed = expense.needWant == NeedWant.Need
                                Row(
                                    modifier = Modifier
                                        .background(bg)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = BudgetLogic.formatExpenseDate(expense.date),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary,
                                        modifier = Modifier.width(108.dp)
                                    )
                                    Box(modifier = Modifier.width(68.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    if (isNeed) colors.accent.copy(alpha = 0.2f)
                                                    else colors.warning.copy(alpha = 0.2f)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = expense.needWant.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.5.sp
                                                ),
                                                color = if (isNeed) colors.accent else colors.warning
                                            )
                                        }
                                    }
                                    Text(
                                        text = expense.category.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(110.dp)
                                    )
                                    Text(
                                        text = expense.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(150.dp)
                                    )
                                    Text(
                                        text = BudgetLogic.formatPeso(expense.amount),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = colors.accent,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(96.dp)
                                    )
                                }
                                if (idx < sortedExpenses.lastIndex) {
                                    HorizontalDivider(
                                        color = colors.border.copy(alpha = 0.5f),
                                        modifier = Modifier.width(556.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Grand Total: ${BudgetLogic.formatPeso(grandTotal)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily
                    ),
                    color = colors.accent,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val breakdownSection: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Category Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                ThemedCard(borderColor = colors.border, backgroundColor = colors.bg) {
                    if (categoryTotals.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No category data yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            categoryTotals.forEach { (category, total) ->
                                val pct = if (grandTotal > 0.0) {
                                    ((total / grandTotal) * 100.0).roundToInt()
                                } else {
                                    0
                                }
                                ThemedCard(borderColor = colors.border) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${category.emoji} ${category.displayName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${BudgetLogic.formatPeso(total)} ($pct%)",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = colors.accent
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.bg)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                                .background(category.color)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                tableSection(Modifier.weight(1.4f))
                breakdownSection(Modifier.weight(1f))
            }
        } else {
            tableSection(Modifier.fillMaxWidth())
            breakdownSection(Modifier.fillMaxWidth())
        }
    }

    BudgetConfirmDialog(
        open = confirmClear,
        title = "Are you sure?",
        message = "Clear ALL expense history? This can't be undone.",
        confirmLabel = "Clear All",
        confirmVariant = ConfirmVariant.DANGER,
        onConfirm = {
            onClearAll()
            confirmClear = false
        },
        onDismiss = { confirmClear = false }
    )
}
