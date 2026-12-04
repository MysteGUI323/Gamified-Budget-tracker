package com.studentbudget.tracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import kotlin.math.max
import kotlin.math.min

/** One emoji per rank title, index matches [BudgetLogic.TITLES]. */
val RANK_EMOJIS = listOf("", "🪙", "📘", "🐷", "⚔️", "🛡️", "🔮", "👑", "🦉", "💎", "🏆")

fun rankEmoji(level: Int): String = RANK_EMOJIS[level.coerceIn(1, RANK_EMOJIS.lastIndex)]

/** Readable text color for any filled background. */
fun onColorFor(background: Color): Color =
    if (background.luminance() > 0.45f) Color(0xFF11131A) else Color.White

/** Snapshot of the player's XP progress, shared by every XP widget. */
data class XpProgress(
    val level: Int,
    val title: String,
    val currentLevelXP: Int,
    val neededXP: Int,
    val totalXP: Int,
    val nextTitle: String?,
    val isMaxRank: Boolean
) {
    val fraction: Float
        get() = if (neededXP > 0) (currentLevelXP.toFloat() / neededXP).coerceIn(0f, 1f) else 1f
    val xpToNext: Int
        get() = max(neededXP - currentLevelXP, 0)

    companion object {
        fun from(totalXP: Int, level: Int): XpProgress {
            val maxIdx = BudgetLogic.TITLES.lastIndex
            return XpProgress(
                level = level,
                title = BudgetLogic.getRankTitle(level),
                currentLevelXP = BudgetLogic.getCurrentLevelXP(totalXP, level),
                neededXP = BudgetLogic.xpForNextLevel(level),
                totalXP = totalXP,
                nextTitle = if (level < maxIdx) BudgetLogic.TITLES[min(level + 1, maxIdx)] else null,
                isMaxRank = level >= maxIdx
            )
        }
    }
}

@Composable
fun ThemedCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BudgetTheme.colors.border,
    backgroundColor: Color = BudgetTheme.colors.card,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = backgroundColor,
        shape = shape,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/** Small uppercase heading used above groups of cards. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = BudgetTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            color = colors.textSecondary,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent
                )
            }
        }
    }
}

@Composable
fun BudgetProgressBar(
    progressFraction: Float,
    fillColor: Color,
    overlayText: String,
    modifier: Modifier = Modifier,
    height: Dp = 22.dp,
    trackColor: Color = BudgetTheme.colors.cardAlt
) {
    val colors = BudgetTheme.colors
    val clamped = progressFraction.coerceIn(0f, 1f)
    val animatedWidth by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 450),
        label = "progress_bar"
    )
    val shape = RoundedCornerShape(50)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(animatedWidth)
                .clip(shape)
                .background(fillColor)
        )
        if (overlayText.isNotEmpty()) {
            Text(
                text = overlayText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (clamped > 0.5f) onColorFor(fillColor) else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
    }
}

/** Slim gold XP bar with a soft gradient. */
@Composable
fun XpBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp
) {
    val colors = BudgetTheme.colors
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "xp_bar"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(colors.cardAlt)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(colors.xp.copy(alpha = 0.75f), colors.xp)
                    )
                )
        )
    }
}

/** Round level badge with a gold ring and the rank emoji. */
@Composable
fun RankBadge(
    level: Int,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    locked: Boolean = false,
    highlighted: Boolean = false
) {
    val colors = BudgetTheme.colors
    val ringColor = when {
        locked -> colors.border
        highlighted -> colors.xp
        else -> colors.xp.copy(alpha = 0.6f)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (locked) {
                    Brush.radialGradient(listOf(colors.cardAlt, colors.cardAlt))
                } else {
                    Brush.radialGradient(listOf(colors.xp.copy(alpha = 0.28f), colors.card))
                }
            )
            .border(width = if (highlighted) 3.dp else 2.dp, color = ringColor, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (locked) "🔒" else rankEmoji(level),
            fontSize = (size.value * 0.42f).sp,
            textAlign = TextAlign.Center
        )
    }
}

/** Compact level + XP pill for the top bar. */
@Composable
fun LevelChip(
    progress: XpProgress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = colors.card,
        border = BorderStroke(1.dp, colors.xp.copy(alpha = 0.45f)),
        modifier = modifier.testTag("top_bar_level_chip")
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.xp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${progress.level}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.onXp
                )
            }
            Column(modifier = Modifier.width(64.dp)) {
                Text(
                    text = if (progress.isMaxRank) "MAX" else "${progress.currentLevelXP}/${progress.neededXP}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.textPrimary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(3.dp))
                XpBar(fraction = progress.fraction, height = 5.dp)
            }
        }
    }
}

/** Full-width player card: badge, level, title and XP bar. */
@Composable
fun PlayerCard(
    progress: XpProgress,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = BudgetTheme.colors
    ThemedCard(
        modifier = modifier.testTag("player_card"),
        borderColor = if (highlighted) colors.xp else colors.xp.copy(alpha = 0.35f),
        backgroundColor = colors.card,
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RankBadge(level = progress.level, size = 60.dp, highlighted = true)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LEVEL ${progress.level}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = colors.xp
                )
                Text(
                    text = progress.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        XpBar(fraction = progress.fraction, height = 12.dp)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (progress.isMaxRank) {
                    "Max rank reached • ${progress.totalXP} XP"
                } else {
                    "${progress.currentLevelXP} / ${progress.neededXP} XP"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            if (progress.nextTitle != null) {
                Text(
                    text = "${progress.xpToNext} XP to ${progress.nextTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun BudgetStatCard(
    title: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    Surface(
        modifier = modifier,
        color = colors.cardAlt,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** Two-or-more option pill toggle. */
@Composable
fun <T> SegmentedToggle(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = BudgetTheme.colors.accent,
    testTagPrefix: String = "segment"
) {
    val colors = BudgetTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(colors.cardAlt)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) selectedColor else Color.Transparent)
                    .clickable { onSelect(option) }
                    .testTag("${testTagPrefix}_$index"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) onColorFor(selectedColor) else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
fun budgetTextFieldColors(): TextFieldColors {
    val colors = BudgetTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.input,
        unfocusedContainerColor = colors.input,
        disabledContainerColor = colors.input,
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = Color.Transparent,
        disabledBorderColor = Color.Transparent,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.accent
    )
}

@Composable
fun filledButtonColors(container: Color) = ButtonDefaults.buttonColors(
    containerColor = container,
    contentColor = onColorFor(container),
    disabledContainerColor = BudgetTheme.colors.cardAlt,
    disabledContentColor = BudgetTheme.colors.textSecondary
)

enum class ConfirmVariant {
    ACCENT,
    SUCCESS,
    DANGER
}

@Composable
fun BudgetConfirmDialog(
    open: Boolean,
    title: String,
    message: String,
    confirmLabel: String = "Yes",
    confirmVariant: ConfirmVariant = ConfirmVariant.ACCENT,
    infoOnly: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!open) return
    val colors = BudgetTheme.colors
    val confirmColor = when (confirmVariant) {
        ConfirmVariant.DANGER -> colors.danger
        ConfirmVariant.SUCCESS -> colors.success
        ConfirmVariant.ACCENT -> colors.accent
    }

    AlertDialog(
        onDismissRequest = if (infoOnly) onConfirm else onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = filledButtonColors(confirmColor),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_confirm_button")
            ) {
                Text(if (infoOnly) "OK" else confirmLabel)
            }
        },
        dismissButton = if (!infoOnly) {
            {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dialog_cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        } else {
            null
        }
    )
}

/** Pop-up shown when the player reaches a new level. */
@Composable
fun LevelUpCelebration(
    level: Int?,
    onDismiss: () -> Unit
) {
    if (level == null) return
    val colors = BudgetTheme.colors
    val badgeScale = remember(level) { Animatable(0.3f) }
    LaunchedEffect(level) {
        badgeScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.card,
            border = BorderStroke(2.dp, colors.xp),
            modifier = Modifier.testTag("level_up_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "✨ LEVEL UP ✨",
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 2.sp),
                    color = colors.xp
                )
                Spacer(modifier = Modifier.height(18.dp))
                RankBadge(
                    level = level,
                    size = 112.dp,
                    highlighted = true,
                    modifier = Modifier.scale(badgeScale.value)
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Level $level",
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = colors.textPrimary
                )
                Text(
                    text = BudgetLogic.getRankTitle(level),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.xp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your saving habit is paying off. Keep it going!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onDismiss,
                    colors = filledButtonColors(colors.xp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("level_up_dismiss_button")
                ) {
                    Text("Nice!", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
