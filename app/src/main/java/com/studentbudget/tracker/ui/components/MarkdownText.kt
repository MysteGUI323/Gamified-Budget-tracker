package com.studentbudget.tracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studentbudget.tracker.domain.AdvisorLogic
import com.studentbudget.tracker.domain.InlineToken
import com.studentbudget.tracker.domain.MarkdownBlock
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily

@Composable
fun MarkdownText(
    content: String,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    val uriHandler = LocalUriHandler.current
    val blocks = remember(content) { AdvisorLogic.parseMarkdownBlocks(content) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val annotated = buildInlineAnnotatedString(block.tokens)
                    InlineAnnotatedText(
                        annotated = annotated,
                        baseStyle = MaterialTheme.typography.titleSmall.copy(
                            color = colors.accent,
                            fontSize = if (block.level == 1) 15.sp else 14.sp
                        ),
                        onLinkClick = { url -> runCatching { uriHandler.openUri(url) } }
                    )
                }

                is MarkdownBlock.UnorderedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.items.forEach { tokens ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.accent,
                                    fontWeight = FontWeight.Bold
                                )
                                InlineAnnotatedText(
                                    annotated = buildInlineAnnotatedString(tokens),
                                    baseStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = colors.textPrimary,
                                        lineHeight = 20.sp
                                    ),
                                    modifier = Modifier.weight(1f),
                                    onLinkClick = { url -> runCatching { uriHandler.openUri(url) } }
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.OrderedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.items.forEachIndexed { index, tokens ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${index + 1}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.accent,
                                    fontWeight = FontWeight.Bold
                                )
                                InlineAnnotatedText(
                                    annotated = buildInlineAnnotatedString(tokens),
                                    baseStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = colors.textPrimary,
                                        lineHeight = 20.sp
                                    ),
                                    modifier = Modifier.weight(1f),
                                    onLinkClick = { url -> runCatching { uriHandler.openUri(url) } }
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.Paragraph -> {
                    InlineAnnotatedText(
                        annotated = buildInlineAnnotatedString(block.tokens),
                        baseStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = colors.textPrimary,
                            lineHeight = 20.sp
                        ),
                        onLinkClick = { url -> runCatching { uriHandler.openUri(url) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun buildInlineAnnotatedString(tokens: List<InlineToken>): AnnotatedString {
    val colors = BudgetTheme.colors
    return remember(tokens, colors) {
        buildAnnotatedString {
            tokens.forEach { token ->
                when (token) {
                    is InlineToken.Text -> append(token.value)
                    is InlineToken.Bold -> {
                        pushStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                        append(token.value)
                        pop()
                    }
                    is InlineToken.Code -> {
                        pushStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = colors.accent,
                                background = colors.bg
                            )
                        )
                        append(" ${token.value} ")
                        pop()
                    }
                    is InlineToken.Link -> {
                        pushStringAnnotation(tag = "URL", annotation = token.href)
                        pushStyle(
                            SpanStyle(
                                color = colors.accent,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        append(token.label)
                        pop()
                        pop()
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun InlineAnnotatedText(
    annotated: AnnotatedString,
    baseStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    onLinkClick: (String) -> Unit
) {
    ClickableText(
        text = annotated,
        style = baseStyle,
        modifier = modifier,
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                .firstOrNull()
                ?.let { onLinkClick(it.item) }
        }
    )
}
