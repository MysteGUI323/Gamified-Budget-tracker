package com.studentbudget.tracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studentbudget.tracker.domain.BudgetLogic
import com.studentbudget.tracker.model.DailySpendingPoint
import com.studentbudget.tracker.model.Expense
import com.studentbudget.tracker.model.ExpenseCategory
import com.studentbudget.tracker.ui.theme.BudgetTheme
import com.studentbudget.tracker.ui.theme.JetBrainsMonoFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class DonutSlice(
    val category: ExpenseCategory,
    val value: Double,
    val startAngle: Float,
    val sweepAngle: Float
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpendingDonutChart(
    expenses: List<Expense>,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    var selectedCategory by remember { mutableStateOf<ExpenseCategory?>(null) }

    val total = remember(expenses) { expenses.sumOf { it.amount } }
    val slices = remember(expenses, total) {
        if (total <= 0.0) {
            emptyList()
        } else {
            var currentAngle = -90f
            ExpenseCategory.entries.mapNotNull { cat ->
                val catSum = expenses.filter { it.category == cat }.sumOf { it.amount }
                if (catSum <= 0.0) {
                    null
                } else {
                    val sweep = ((catSum / total) * 360.0).toFloat()
                    val slice = DonutSlice(
                        category = cat,
                        value = catSum,
                        startAngle = currentAngle,
                        sweepAngle = sweep
                    )
                    currentAngle += sweep
                    slice
                }
            }
        }
    }

    val activeSlice = remember(selectedCategory, slices) {
        selectedCategory?.let { sel -> slices.firstOrNull { it.category == sel } }
    }

    ThemedCard(
        modifier = modifier.testTag("spending_donut_chart"),
        borderColor = colors.border,
        backgroundColor = colors.card
    ) {
        Text(
            text = "Spending Breakdown",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(168.dp)
                    .pointerInput(slices) {
                        detectTapGestures { offset ->
                            if (slices.isEmpty()) return@detectTapGestures
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val outerRadius = size.width / 2f
                            val innerRadius = outerRadius * 0.42f
                            if (dist < innerRadius || dist > outerRadius) {
                                selectedCategory = null
                                return@detectTapGestures
                            }
                            var angle = (atan2(dy, dx) * 180.0 / PI).toFloat()
                            if (angle < -90f) angle += 360f
                            val hit = slices.firstOrNull { s ->
                                angle >= s.startAngle && angle <= (s.startAngle + s.sweepAngle)
                            }
                            selectedCategory = if (hit?.category == selectedCategory) null else hit?.category
                        }
                    }
            ) {
                val baseStroke = 32.dp.toPx()
                val inset = baseStroke / 2f + 4.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                if (slices.isEmpty()) {
                    drawArc(
                        color = colors.border,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = baseStroke)
                    )
                } else {
                    slices.forEach { slice ->
                        val isSelected = selectedCategory == slice.category
                        val alpha = if (selectedCategory != null && !isSelected) 0.45f else 1f
                        val strokeWidth = if (isSelected) baseStroke + 5.dp.toPx() else baseStroke
                        drawArc(
                            color = slice.category.color.copy(alpha = alpha),
                            startAngle = slice.startAngle,
                            sweepAngle = slice.sweepAngle,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (total <= 0.0) {
                    Text(
                        text = "No expenses yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                } else if (activeSlice != null) {
                    Text(
                        text = activeSlice.category.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = BudgetLogic.formatPeso(activeSlice.value),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily
                        ),
                        color = colors.textPrimary
                    )
                } else {
                    Text(
                        text = "₱${total.roundToInt()}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily
                        ),
                        color = colors.textPrimary
                    )
                }
            }
        }

        if (slices.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slices.forEach { slice ->
                    val pct = ((slice.value / total) * 100.0).roundToInt()
                    val isSelected = selectedCategory == slice.category
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) colors.input else Color.Transparent)
                            .clickable {
                                selectedCategory = if (isSelected) null else slice.category
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(slice.category.color)
                        )
                        Text(
                            text = "${slice.category.displayName} $pct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DailySpendingLineChart(
    points: List<DailySpendingPoint>,
    modifier: Modifier = Modifier
) {
    val colors = BudgetTheme.colors
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    val thirtyDayTotal = remember(points) { points.sumOf { it.total } }
    val maxVal = remember(points) {
        val peak = points.maxOfOrNull { it.total } ?: 0.0
        if (peak <= 0.0) 100.0 else peak * 1.15
    }

    ThemedCard(
        modifier = modifier.testTag("daily_spending_chart"),
        borderColor = colors.border,
        backgroundColor = colors.card
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "📈 Daily Spending (Last 30 Days)",
                style = MaterialTheme.typography.titleSmall,
                color = colors.accent
            )
            Text(
                text = "30-Day Total: ${BudgetLogic.formatPeso(thirtyDayTotal)}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily
                ),
                color = colors.textSecondary
            )
        }

        val activePoint = selectedIndex?.let { idx -> points.getOrNull(idx) }
        if (activePoint != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = colors.bg,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, colors.accent)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activePoint.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "Spent: ${BudgetLogic.formatPeso(activePoint.total)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily
                        ),
                        color = colors.accent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .height(150.dp)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "₱${maxVal.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = colors.textSecondary
                )
                Text(
                    text = "₱${(maxVal / 2.0).roundToInt()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = colors.textSecondary
                )
                Text(
                    text = "₱0",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = colors.textSecondary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.isEmpty()) return@detectTapGestures
                                val stepX = if (points.size > 1) {
                                    size.width / (points.size - 1).toFloat()
                                } else {
                                    size.width.toFloat()
                                }
                                val idx = ((offset.x / stepX).roundToInt())
                                    .coerceIn(0, points.lastIndex)
                                selectedIndex = if (selectedIndex == idx) null else idx
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val topPad = 8.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

                    // Horizontal dashed gridlines
                    listOf(0f, 0.5f, 1f).forEach { ratio ->
                        val y = topPad + chartH * ratio
                        drawLine(
                            color = colors.border.copy(alpha = 0.6f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    if (points.isNotEmpty()) {
                        val stepX = if (points.size > 1) w / (points.size - 1).toFloat() else w
                        val coords = points.mapIndexed { idx, pt ->
                            val x = idx * stepX
                            val norm = (pt.total / maxVal).toFloat().coerceIn(0f, 1f)
                            val y = topPad + chartH * (1f - norm)
                            Offset(x, y)
                        }

                        val path = Path().apply {
                            coords.forEachIndexed { idx, offset ->
                                if (idx == 0) moveTo(offset.x, offset.y)
                                else lineTo(offset.x, offset.y)
                            }
                        }

                        drawPath(
                            path = path,
                            color = colors.accent,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        coords.forEachIndexed { idx, offset ->
                            val isSelected = selectedIndex == idx
                            if (isSelected) {
                                drawCircle(
                                    color = colors.card,
                                    radius = 6.dp.toPx(),
                                    center = offset
                                )
                                drawCircle(
                                    color = colors.warning,
                                    radius = 4.5.dp.toPx(),
                                    center = offset
                                )
                            } else if (points[idx].total > 0.0 || idx % 5 == 0 || idx == points.lastIndex) {
                                drawCircle(
                                    color = colors.accent,
                                    radius = 2.5.dp.toPx(),
                                    center = offset
                                )
                            }
                        }
                    }
                }

                if (points.size >= 30) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(0, 7, 14, 21, 29).forEach { idx ->
                            Text(
                                text = points[idx].label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
