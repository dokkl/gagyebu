package com.dokkl.gagyebu.ui.stats

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.ui.components.EmptyState
import com.dokkl.gagyebu.ui.components.CategoryBadge
import com.dokkl.gagyebu.domain.CategorySum
import com.dokkl.gagyebu.domain.MethodSum
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.components.DonutChart
import com.dokkl.gagyebu.ui.components.DonutSlice
import com.dokkl.gagyebu.ui.components.MonthSelector
import com.dokkl.gagyebu.ui.components.MonthlyBarChart
import com.dokkl.gagyebu.ui.components.TypeToggle
import com.dokkl.gagyebu.ui.theme.ExpenseColor
import com.dokkl.gagyebu.ui.theme.IncomeColor
import com.dokkl.gagyebu.util.formatWon
import java.time.YearMonth

@Composable
fun StatsScreen(
    onCategoryClick: (categoryId: Long, month: YearMonth) -> Unit,
    onTransactionClick: (transactionId: Long) -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val typeLabel = if (state.type == TransactionType.EXPENSE) "지출" else "수입"

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            MonthSelector(state.month, viewModel::previousMonth, viewModel::nextMonth)
            TypeToggle(
                selected = state.type,
                onSelect = viewModel::onTypeChange,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            // 저금이 리포트는 지출 기준이다
            if (state.type == TransactionType.EXPENSE) {
                insights.report?.let { ReportCard(it) }
                if (insights.duplicates.isNotEmpty()) {
                    DuplicateCard(insights.duplicates, onOpen = onTransactionClick, onDismiss = viewModel::dismissDuplicate)
                }
            }
            if (state.categorySums.isEmpty()) {
                EmptyState(
                    title = "이 달의 $typeLabel 내역이 없어요",
                    message = "기록이 쌓이면 저금이가 어디에 많이 썼는지 한눈에 보여 드릴게요.",
                )
            } else {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    DonutChart(
                        slices = state.categorySums.map { DonutSlice(it.total, Color(it.color)) },
                        centerLabel = "총 $typeLabel",
                        centerValue = formatWon(state.total),
                        // 가장 많이 쓴(번) 카테고리의 이모지
                        centerEmoji = state.categorySums.first().emoji.ifBlank { null },
                    )
                }
            }
        }

        items(state.categorySums, key = { it.categoryId }) { sum ->
            CategoryRow(sum, state.total, onClick = { onCategoryClick(sum.categoryId, state.month) })
        }

        if (state.type == TransactionType.EXPENSE && insights.recurring.isNotEmpty()) {
            item { RecurringCard(insights.recurring) }
        }

        if (state.methodSums.isNotEmpty()) {
            item {
                MethodCard(title = "결제수단별 $typeLabel", sums = state.methodSums)
            }
        }

        item {
            Card(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("최근 6개월 $typeLabel", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(12.dp))
                    MonthlyBarChart(
                        data = state.trend,
                        barColor = if (state.type == TransactionType.EXPENSE) ExpenseColor else IncomeColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(sum: CategorySum, total: Long, onClick: () -> Unit) {
    val ratio = if (total == 0L) 0f else sum.total.toFloat() / total
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "${sum.name} 내역 보기", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(sum.emoji, sum.color, size = 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(sum.name, modifier = Modifier.weight(1f))
            Text(
                "${(ratio * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Text(formatWon(sum.total), fontWeight = FontWeight.Medium)
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { ratio },
            color = Color(sum.color),
            trackColor = Color(sum.color).copy(alpha = 0.15f),
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().height(8.dp),
        )
    }
}

/** 결제수단 색. 카테고리 색과 겹치지 않도록 차분한 톤으로 고정한다. */
private fun PaymentMethod?.color(): Color = when (this) {
    PaymentMethod.CREDIT_CARD -> Color(0xFFA5B4EC)
    PaymentMethod.CHECK_CARD -> Color(0xFF8ED7C3)
    PaymentMethod.BANK -> Color(0xFFFFC98B)
    PaymentMethod.CASH -> Color(0xFFC8AFA4)
    null -> Color(0xFFD9D2CE)
}

private val MethodSum.label: String get() = method?.label ?: "미지정"

@Composable
private fun MethodCard(title: String, sums: List<MethodSum>) {
    val total = sums.sumOf { it.total }.coerceAtLeast(1)
    Card(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(12.dp))

            // 100% 누적 막대
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp)),
            ) {
                sums.filter { it.total > 0 }.forEach { sum ->
                    Box(
                        Modifier
                            .weight(sum.total.toFloat() / total)
                            .fillMaxHeight()
                            .background(sum.method.color()),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            sums.forEach { sum ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(12.dp).background(sum.method.color(), CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(sum.label, modifier = Modifier.weight(1f))
                    Text(
                        "${sum.total * 100 / total}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(formatWon(sum.total), fontWeight = FontWeight.Medium)
                }
            }

            if (sums.any { it.method == null }) {
                Text(
                    "미지정: 결제수단을 고르지 않았거나 자동으로 판별하지 못한 내역이에요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
