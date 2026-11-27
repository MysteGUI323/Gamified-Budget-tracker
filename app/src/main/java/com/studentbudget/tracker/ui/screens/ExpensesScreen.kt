package com.studentbudget.tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.KeyboardType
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
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    onAddExpense: (String, Double, ExpenseCategory, NeedWant) -> Unit,
    onUpdateExpense: (Expense, String, Double, ExpenseCategory, NeedWant) -> Unit,
    onRemoveExpense: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    var searchText by remember { mutableStateOf("") }
    var filterCategory by remember { mutableStateOf<String>("All Categories") }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    // Add / Edit Dialog state
    var modalOpen by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var descInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var categoryInput by remember { mutableStateOf(ExpenseCategory.Food) }
    var needWantInput by remember { mutableStateOf(NeedWant.Need) }
    var formError by remember { mutableStateOf<String?>(null) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    // Alert / Confirm Dialog
    var alertTitle by remember { mutableStateOf("") }
    var alertMessage by remember { mutableStateOf("") }
    var alertInfoOnly by remember { mutableStateOf(true) }
    var alertOpen by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    val filteredExpenses = remember(expenses, searchText, filterCategory) {
        val q = searchText.trim().lowercase()
        expenses.filter { e ->
            val matchesText = q.isEmpty() || e.description.lowercase().contains(q)
            val matchesCat =
                filterCategory == "All Categories" || e.category.displayName == filterCategory
            matchesText && matchesCat
        }
    }

    val filteredTotal = remember(filteredExpenses) {
        filteredExpenses.sumOf { it.amount }
    }

    fun openAddModal() {
        editingExpense = null
        descInput = ""
        amountInput = ""
        categoryInput = ExpenseCategory.Food
        needWantInput = NeedWant.Need
        formError = null
        modalOpen = true
    }

    fun openEditModal(target: Expense? = null) {
        val resolved = target ?: filteredExpenses.firstOrNull { it.id == selectedId }
        if (resolved == null) {
            alertTitle = "Oops"
            alertMessage = "Select an expense to edit first."
            alertInfoOnly = true
            pendingDeleteId = null
            alertOpen = true
            return
        }
        editingExpense = resolved
        descInput = resolved.description
        amountInput = String.format(Locale.US, "%.2f", resolved.amount)
        categoryInput = resolved.category
        needWantInput = resolved.needWant
        formError = null
        modalOpen = true
    }

    fun triggerRemoveSelected() {
        val targetId = selectedId
        if (targetId == null || filteredExpenses.none { it.id == targetId }) {
            alertTitle = "Oops"
            alertMessage = "Select an expense to remove first."
            alertInfoOnly = true
            pendingDeleteId = null
            alertOpen = true
            return
        }
        alertTitle = "Confirm"
        alertMessage = "Remove this expense?"
        alertInfoOnly = false
        pendingDeleteId = targetId
        alertOpen = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search / Filter Card
        ThemedCard(borderColor = colors.accent) {
            Text(
                text = "🔍 Search Expenses",
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent
            )
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = { Text("Search by description...", color = colors.textSecondary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = colors.textSecondary
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.input,
                    unfocusedContainerColor = colors.input,
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.border,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { filterMenuExpanded = true },
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.input,
                            contentColor = colors.textPrimary
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("expense_category_filter_button")
                    ) {
                        Text(
                            text = filterCategory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Filter category"
                        )
                    }

                    DropdownMenu(
                        expanded = filterMenuExpanded,
                        onDismissRequest = { filterMenuExpanded = false },
                        modifier = Modifier.background(colors.card)
                    ) {
                        DropdownMenuItem(
                            text = { Text("All Categories", color = colors.textPrimary) },
                            onClick = {
                                filterCategory = "All Categories"
                                filterMenuExpanded = false
                            }
                        )
                        ExpenseCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${cat.emoji} ${cat.displayName}",
                                        color = colors.textPrimary
                                    )
                                },
                                onClick = {
                                    filterCategory = cat.displayName
                                    filterMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Button(
                    onClick = { openAddModal() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                    Text("Add Expense")
                }
            }
        }

        // List Header
        Text(
            text = "📋 Recent Expenses",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary
        )

        // Expense List Container
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            color = colors.card,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, colors.border)
        ) {
            if (filteredExpenses.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (expenses.isEmpty()) {
                            "No expenses logged yet. Tap \"Add Expense\" to start."
                        } else {
                            "No expenses match your filter."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("expense_list")
                ) {
                    itemsIndexed(filteredExpenses, key = { _, item -> item.id }) { idx, expense ->
                        val isSelected = expense.id == selectedId
                        val isNeed = expense.needWant == NeedWant.Need
                        val rowBg = when {
                            isSelected -> colors.accent
                            idx % 2 == 0 -> colors.card
                            else -> colors.cardAlt
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .combinedClickable(
                                    onClick = {
                                        selectedId = if (isSelected) null else expense.id
                                    },
                                    onDoubleClick = { openEditModal(expense) },
                                    onLongClick = { openEditModal(expense) }
                                )
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("expense_row_${expense.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                when {
                                                    isSelected -> Color.White.copy(alpha = 0.22f)
                                                    isNeed -> colors.success.copy(alpha = 0.20f)
                                                    else -> colors.warning.copy(alpha = 0.20f)
                                                }
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "[${expense.needWant.label}]",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.5.sp
                                            ),
                                            color = when {
                                                isSelected -> Color.White
                                                isNeed -> colors.success
                                                else -> colors.warning
                                            }
                                        )
                                    }

                                    Text(
                                        text = expense.description,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (isSelected) Color.White else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }

                                Spacer(modifier = Modifier.padding(horizontal = 4.dp))

                                Text(
                                    text = BudgetLogic.formatPeso(expense.amount),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    color = if (isSelected) Color.White else colors.textPrimary
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "[${BudgetLogic.formatExpenseDate(expense.date)}] ${expense.category.emoji} ${expense.category.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) {
                                    Color.White.copy(alpha = 0.85f)
                                } else {
                                    colors.textSecondary
                                }
                            )
                        }

                        if (idx < filteredExpenses.lastIndex) {
                            HorizontalDivider(
                                color = colors.border.copy(alpha = 0.4f),
                                thickness = 1.dp
                            )
                        }
                    }
                }
            }
        }

        // Actions + Total Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Total: ${BudgetLogic.formatPeso(filteredTotal)}" +
                    if (filteredExpenses.size < expenses.size) {
                        " (${filteredExpenses.size}/${expenses.size})"
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily
                ),
                color = colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { openEditModal() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_selected_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Selected"
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                    Text("Edit")
                }

                Button(
                    onClick = { triggerRemoveSelected() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("remove_selected_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remove Selected"
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                    Text("Remove")
                }
            }
        }
    }

    // Add / Edit Expense Modal Dialog
    if (modalOpen) {
        AlertDialog(
            onDismissRequest = { modalOpen = false },
            containerColor = colors.bg,
            title = {
                Text(
                    text = if (editingExpense != null) "✏️ Edit Expense" else "➕ Add New Expense",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.accent
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("Description") },
                        placeholder = { Text("e.g. Lunch at canteen") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.input,
                            unfocusedContainerColor = colors.input,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_modal_desc_input")
                    )

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (₱)") },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.input,
                            unfocusedContainerColor = colors.input,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_modal_amount_input")
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { categoryDropdownExpanded = true },
                            border = BorderStroke(1.dp, colors.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.input,
                                contentColor = colors.textPrimary
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("expense_modal_category_button")
                        ) {
                            Text(
                                text = "Category: ${categoryInput.emoji} ${categoryInput.displayName}",
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select category"
                            )
                        }

                        DropdownMenu(
                            expanded = categoryDropdownExpanded,
                            onDismissRequest = { categoryDropdownExpanded = false },
                            modifier = Modifier.background(colors.card)
                        ) {
                            ExpenseCategory.entries.forEach { cat ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "${cat.emoji} ${cat.displayName}",
                                            color = colors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        categoryInput = cat
                                        categoryDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { needWantInput = NeedWant.Need },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (needWantInput == NeedWant.Need) {
                                    colors.accent
                                } else {
                                    colors.border
                                },
                                contentColor = if (needWantInput == NeedWant.Need) {
                                    Color.White
                                } else {
                                    colors.textSecondary
                                }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("expense_modal_need_button")
                        ) {
                            Text("✅ Need")
                        }

                        Button(
                            onClick = { needWantInput = NeedWant.Want },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (needWantInput == NeedWant.Want) {
                                    colors.warning
                                } else {
                                    colors.border
                                },
                                contentColor = if (needWantInput == NeedWant.Want) {
                                    Color.White
                                } else {
                                    colors.textSecondary
                                }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("expense_modal_want_button")
                        ) {
                            Text("🛍 Want")
                        }
                    }

                    if (formError != null) {
                        Text(
                            text = formError!!,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = colors.danger
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = descInput.trim()
                        if (trimmed.isEmpty()) {
                            formError = "Description can't be empty."
                            return@Button
                        }
                        val parsed = amountInput.trim().toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            formError = "Enter a valid amount greater than 0."
                            return@Button
                        }
                        val target = editingExpense
                        if (target != null) {
                            onUpdateExpense(target, trimmed, parsed, categoryInput, needWantInput)
                        } else {
                            onAddExpense(trimmed, parsed, categoryInput, needWantInput)
                        }
                        modalOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("expense_modal_submit_button")
                ) {
                    Text(if (editingExpense != null) "Save Changes" else "Add Expense")
                }
            },
            dismissButton = {
                Button(
                    onClick = { modalOpen = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.warning,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("expense_modal_cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    BudgetConfirmDialog(
        open = alertOpen,
        title = alertTitle,
        message = alertMessage,
        confirmLabel = "Remove",
        confirmVariant = ConfirmVariant.DANGER,
        infoOnly = alertInfoOnly,
        onConfirm = {
            val toDelete = pendingDeleteId
            if (!alertInfoOnly && toDelete != null) {
                onRemoveExpense(toDelete)
                selectedId = null
            }
            alertOpen = false
            pendingDeleteId = null
        },
        onDismiss = {
            alertOpen = false
            pendingDeleteId = null
        }
    )
}
