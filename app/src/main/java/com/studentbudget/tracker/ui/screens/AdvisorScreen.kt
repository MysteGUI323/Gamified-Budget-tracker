package com.studentbudget.tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studentbudget.tracker.domain.AdvisorLogic
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.model.AppState
import com.studentbudget.tracker.model.ChatMessage
import com.studentbudget.tracker.model.ChatRole
import com.studentbudget.tracker.ui.AdvisorChatUiState
import com.studentbudget.tracker.ui.QuickTipsUiState
import com.studentbudget.tracker.ui.components.BudgetConfirmDialog
import com.studentbudget.tracker.ui.components.ConfirmVariant
import com.studentbudget.tracker.ui.components.MarkdownText
import com.studentbudget.tracker.ui.components.ThemedCard
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private fun formatMessageTime(epochMs: Long): String {
    return try {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(epochMs))
    } catch (_: Exception) {
        ""
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvisorScreen(
    state: AppState,
    messages: List<ChatMessage>,
    chatUiState: AdvisorChatUiState,
    quickTipsState: QuickTipsUiState,
    useWebSearch: Boolean,
    onToggleWebSearch: () -> Unit,
    onFetchQuickTips: () -> Unit,
    onDismissQuickTips: () -> Unit,
    onSendMessage: (String, Boolean) -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    val uriHandler = LocalUriHandler.current
    var inputText by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val isSending = chatUiState is AdvisorChatUiState.Loading ||
        chatUiState is AdvisorChatUiState.Streaming

    val snapshotMetrics = remember(state) {
        val prorated = BudgetLogic.getProratedBudget(state.monthlyBudget, state.budgetPeriod)
        val periodExpenses = BudgetLogic.getPeriodExpenses(state.expenses, state.budgetPeriod)
        val spent = periodExpenses.sumOf { it.amount }
        val remaining = prorated - spent
        val savingsPct = if (state.savingsGoal > 0.0) {
            min(100, ((state.currentSavings / state.savingsGoal) * 100.0).roundToInt())
        } else {
            0
        }
        Triple(prorated, remaining, savingsPct)
    }

    LaunchedEffect(messages.size, chatUiState) {
        val totalItems = messages.size + if (isSending) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + Action Buttons
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "💬 AI Budget Advisor",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleWebSearch,
                    border = BorderStroke(1.dp, if (useWebSearch) colors.accent else colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (useWebSearch) colors.accent.copy(alpha = 0.15f) else colors.card,
                        contentColor = if (useWebSearch) colors.accent else colors.textSecondary
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("advisor_web_search_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                    Text("Web Search: ${if (useWebSearch) "ON" else "OFF"}")
                }

                Button(
                    onClick = onFetchQuickTips,
                    enabled = quickTipsState !is QuickTipsUiState.Loading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("advisor_quick_checkin_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                    Text(
                        if (quickTipsState is QuickTipsUiState.Loading) "Checking..." else "Quick Check-In"
                    )
                }

                OutlinedButton(
                    onClick = { confirmClear = true },
                    enabled = messages.isNotEmpty(),
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.card,
                        contentColor = colors.textPrimary
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("advisor_clear_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 2.dp))
                    Text("Clear")
                }
            }
        }

        // Live Budget Context Strip
        Surface(
            color = colors.card,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SnapshotMiniItem(
                    label = "${state.budgetPeriod.label} Budget",
                    value = BudgetLogic.formatPeso(snapshotMetrics.first),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                SnapshotMiniItem(
                    label = "Remaining",
                    value = BudgetLogic.formatPeso(snapshotMetrics.second),
                    color = if (snapshotMetrics.second >= 0.0) colors.success else colors.danger,
                    modifier = Modifier.weight(1f)
                )
                SnapshotMiniItem(
                    label = "Saved",
                    value = "${snapshotMetrics.third}%",
                    color = colors.accent,
                    modifier = Modifier.weight(0.75f)
                )
                SnapshotMiniItem(
                    label = "Rank",
                    value = "Lv.${state.level}",
                    color = colors.warning,
                    modifier = Modifier.weight(0.65f)
                )
            }
        }

        // Quick Check-In Card
        if (quickTipsState is QuickTipsUiState.Success) {
            val tipsResult = quickTipsState.result
            ThemedCard(
                borderColor = colors.accent,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.testTag("quick_tips_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⚡ QUICK BUDGET CHECK-IN",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.accent
                    )
                    IconButton(
                        onClick = onDismissQuickTips,
                        modifier = Modifier.testTag("dismiss_quick_tips_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss quick check-in",
                            tint = colors.textSecondary
                        )
                    }
                }
                if (tipsResult.summary.isNotEmpty()) {
                    Text(
                        text = tipsResult.summary,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                tipsResult.tips.forEach { tip ->
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("•", color = colors.accent, fontWeight = FontWeight.Bold)
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        } else if (quickTipsState is QuickTipsUiState.Error) {
            ErrorBanner(
                message = quickTipsState.message,
                showRetry = false,
                onRetry = {},
                onDismiss = onDismissError
            )
        }

        // Chat Thread Container
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            color = colors.card,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (messages.isEmpty() && !isSending) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.bg)
                                .border(1.dp, colors.border, CircleShape)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text("🎓", fontSize = 24.sp)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Ask your Student Budget Advisor",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ask for spending reviews, daily allowance tips, saving strategies, or live web-grounded student deals.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AdvisorLogic.STARTER_PROMPTS.forEachIndexed { idx, prompt ->
                                OutlinedButton(
                                    onClick = { onSendMessage(prompt, false) },
                                    border = BorderStroke(1.dp, colors.border),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = colors.bg,
                                        contentColor = colors.textPrimary
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("starter_prompt_$idx")
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(12.dp)
                            .testTag("advisor_thread"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isUser = msg.role == ChatRole.USER
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isUser) "You" else "Budget Advisor",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = colors.textSecondary
                                    )
                                    if (!isUser && msg.searchUsed) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(colors.accent.copy(alpha = 0.15f))
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "Search-grounded",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp
                                                ),
                                                color = colors.accent
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatMessageTime(msg.timestampEpochMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }

                                Surface(
                                    color = if (isUser) colors.accent else colors.bg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = if (isUser) null else BorderStroke(1.dp, colors.border),
                                    modifier = Modifier.widthIn(max = 520.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        if (isUser) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White
                                            )
                                        } else {
                                            MarkdownText(content = msg.text)
                                        }

                                        if (!isUser && msg.sources.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Web Sources:",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = colors.textSecondary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                msg.sources.forEach { src ->
                                                    Surface(
                                                        color = colors.card,
                                                        shape = RoundedCornerShape(6.dp),
                                                        border = BorderStroke(1.dp, colors.border),
                                                        modifier = Modifier.clickable {
                                                            runCatching { uriHandler.openUri(src.uri) }
                                                        }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(
                                                                horizontal = 8.dp,
                                                                vertical = 4.dp
                                                            ),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.OpenInNew,
                                                                contentDescription = null,
                                                                tint = colors.accent,
                                                                modifier = Modifier.height(12.dp)
                                                            )
                                                            Text(
                                                                text = src.title,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = colors.accent,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (chatUiState is AdvisorChatUiState.Loading) {
                            item(key = "advisor_loading") {
                                Surface(
                                    color = colors.bg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.border)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = colors.accent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.height(16.dp)
                                        )
                                        Text(
                                            text = "Thinking${if (useWebSearch) " & checking Google Search" else ""}...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                        } else if (chatUiState is AdvisorChatUiState.Streaming) {
                            item(key = "advisor_streaming") {
                                Surface(
                                    color = colors.bg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.accent)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        MarkdownText(content = chatUiState.partialText)
                                    }
                                }
                            }
                        }
                    }
                }

                if (chatUiState is AdvisorChatUiState.Error) {
                    val lastUserText = messages.lastOrNull()?.takeIf { it.role == ChatRole.USER }?.text
                    ErrorBanner(
                        message = chatUiState.message,
                        showRetry = lastUserText != null,
                        onRetry = {
                            if (lastUserText != null) {
                                onSendMessage(lastUserText, true)
                            }
                        },
                        onDismiss = onDismissError
                    )
                }

                // Input Bar
                HorizontalDivider(color = colors.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.cardAlt)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                "Ask about spending, savings, or deals...",
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.input,
                            unfocusedContainerColor = colors.input,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("advisor_message_input")
                    )

                    Button(
                        onClick = {
                            val toSend = inputText
                            inputText = ""
                            onSendMessage(toSend, false)
                        },
                        enabled = !isSending && inputText.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("advisor_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send"
                        )
                    }
                }
            }
        }
    }

    BudgetConfirmDialog(
        open = confirmClear,
        title = "Clear conversation?",
        message = "Clear all advisor chat messages? Your budget and expense data will not be affected.",
        confirmLabel = "Clear Chat",
        confirmVariant = ConfirmVariant.DANGER,
        onConfirm = {
            onClearChat()
            confirmClear = false
        },
        onDismiss = { confirmClear = false }
    )
}

@Composable
private fun SnapshotMiniItem(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFamily
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    showRetry: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = BudgetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.danger.copy(alpha = 0.15f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = colors.danger,
            modifier = Modifier.weight(1f)
        )
        Row {
            if (showRetry) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("advisor_retry_button")
                ) {
                    Text("Retry", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("advisor_dismiss_error_button")
            ) {
                Text("Dismiss", color = colors.danger)
            }
        }
    }
}
