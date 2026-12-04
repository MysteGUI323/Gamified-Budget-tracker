package com.studentbudget.tracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.model.NeedWant
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * Add / edit expense dialog. Pass [editing] to edit an existing expense;
 * [onDelete] adds a delete button when editing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditorDialog(
    open: Boolean,
    editing: Expense?,
    onDismiss: () -> Unit,
    onSave: (String, Double, ExpenseCategory, NeedWant, String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    if (!open) return
    val colors = BudgetTheme.colors

    var descInput by remember(editing) { mutableStateOf(editing?.description ?: "") }
    var amountInput by remember(editing) {
        mutableStateOf(editing?.let { String.format(Locale.US, "%.2f", it.amount) } ?: "")
    }
    var categoryInput by remember(editing) { mutableStateOf(editing?.category ?: ExpenseCategory.Food) }
    var needWantInput by remember(editing) { mutableStateOf(editing?.needWant ?: NeedWant.Need) }
    var dateInput by remember(editing) { mutableStateOf(editing?.date ?: BudgetLogic.todayISO()) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var formError by remember(editing) { mutableStateOf<String?>(null) }

    fun submit() {
        val trimmed = descInput.trim()
        if (trimmed.isEmpty()) {
            formError = "Description can't be empty."
            return
        }
        val parsed = amountInput.trim().toDoubleOrNull()
        if (parsed == null || parsed <= 0.0) {
            formError = "Enter a valid amount greater than 0."
            return
        }
        onSave(trimmed, parsed, categoryInput, needWantInput, dateInput)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.card,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .testTag("expense_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (editing != null) "Edit expense" else "New expense",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Amount (₱)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = budgetTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_modal_amount_input")
                )

                OutlinedTextField(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = { Text("Description") },
                    placeholder = { Text("e.g. Lunch at canteen") },
                    singleLine = true,
                    colors = budgetTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_modal_desc_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Date",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.input)
                            .clickable { datePickerOpen = true }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("expense_modal_date_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📅  ${friendlyDate(dateInput)}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accent
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ExpenseCategory.entries.forEach { cat ->
                            val selected = cat == categoryInput
                            FilterChip(
                                selected = selected,
                                onClick = { categoryInput = cat },
                                label = { Text("${cat.emoji} ${cat.displayName}") },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = colors.cardAlt,
                                    labelColor = colors.textSecondary,
                                    selectedContainerColor = cat.color.copy(alpha = 0.22f),
                                    selectedLabelColor = colors.textPrimary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = colors.cardAlt,
                                    selectedBorderColor = cat.color
                                ),
                                modifier = Modifier.testTag("expense_modal_category_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Type",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    SegmentedToggle(
                        options = NeedWant.entries.toList(),
                        selected = needWantInput,
                        label = { if (it == NeedWant.Need) "✅ Need" else "🛍 Want" },
                        onSelect = { needWantInput = it },
                        selectedColor = if (needWantInput == NeedWant.Need) colors.success else colors.warning,
                        testTagPrefix = "expense_modal_needwant"
                    )
                }

                if (formError != null) {
                    Text(
                        text = formError ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.danger
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (editing != null && onDelete != null) {
                        TextButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("expense_modal_delete_button")
                        ) {
                            Text("Delete", color = colors.danger)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, colors.border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("expense_modal_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { submit() },
                        colors = filledButtonColors(colors.accent),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("expense_modal_submit_button")
                    ) {
                        Text(if (editing != null) "Save" else "Add")
                    }
                }
            }
        }
    }

    if (datePickerOpen) {
        ExpenseDatePickerDialog(
            initialDate = dateInput,
            onDismiss = { datePickerOpen = false },
            onConfirm = { picked ->
                dateInput = picked
                datePickerOpen = false
            }
        )
    }
}

/** "Today", "Yesterday", or a formatted date like "Dec 03, 2026". */
fun friendlyDate(iso: String, today: LocalDate = LocalDate.now()): String = when (iso) {
    today.toString() -> "Today"
    today.minusDays(1).toString() -> "Yesterday"
    else -> BudgetLogic.formatExpenseDate(iso)
}

private fun isoToUtcMillis(iso: String): Long {
    val date = runCatching { LocalDate.parse(iso) }.getOrDefault(LocalDate.now())
    return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseDatePickerDialog(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = BudgetTheme.colors
    val todayMillis = remember { isoToUtcMillis(LocalDate.now().toString()) }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = isoToUtcMillis(initialDate),
        selectableDates = object : SelectableDates {
            // No future expenses.
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayMillis
            override fun isSelectableYear(year: Int): Boolean = year <= LocalDate.now().year
        }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("date_picker_confirm_button")
            ) {
                Text("OK", color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        },
        colors = DatePickerDefaults.colors(containerColor = colors.card)
    ) {
        DatePicker(
            state = pickerState,
            colors = DatePickerDefaults.colors(
                containerColor = colors.card,
                selectedDayContainerColor = colors.accent,
                selectedDayContentColor = onColorFor(colors.accent),
                todayDateBorderColor = colors.accent,
                todayContentColor = colors.accent
            )
        )
    }
}

/** One expense row: category icon, description, date/type and amount. */
@Composable
fun ExpenseListItem(
    expense: Expense,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    val isNeed = expense.needWant == NeedWant.Need
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("expense_row_${expense.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(expense.category.color.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = expense.category.emoji, fontSize = 20.sp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = expense.description,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${friendlyDate(expense.date)} • ",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Text(
                    text = expense.needWant.label,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isNeed) colors.success else colors.warning
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "-" + BudgetLogic.formatPeso(expense.amount),
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 14.sp
            ),
            color = colors.textPrimary
        )
    }
}
