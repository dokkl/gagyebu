package com.dokkl.gagyebu.ui.transactions

import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.dokkl.gagyebu.ui.components.pressBounce
import com.dokkl.gagyebu.ui.components.EmptyState
import com.dokkl.gagyebu.ui.theme.AppTheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.domain.MonthlySummary
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.ui.components.DayHeader
import com.dokkl.gagyebu.ui.components.MonthSelector
import com.dokkl.gagyebu.ui.components.TransactionRow
import com.dokkl.gagyebu.ui.theme.ExpenseColor
import com.dokkl.gagyebu.ui.theme.IncomeColor
import com.dokkl.gagyebu.util.formatDayHeader
import com.dokkl.gagyebu.util.formatWon

@Composable
fun TransactionsScreen(
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        floatingActionButton = {
            val fabSource = remember { MutableInteractionSource() }
            FloatingActionButton(onClick = onAdd, interactionSource = fabSource, modifier = Modifier.pressBounce(fabSource)) {
                Icon(Icons.Filled.Add, contentDescription = "내역 추가")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            item {
                MonthSelector(state.month, viewModel::previousMonth, viewModel::nextMonth)
                SummaryCard(state.summary, Modifier.padding(horizontal = 16.dp))
                MethodFilterRow(state.methodFilter, viewModel::onMethodFilterChange)
            }
            if (state.days.isEmpty()) {
                item {
                    if (state.methodFilter == null) {
                        EmptyState(
                            title = "저금이가 첫 기록을 기다려요",
                            message = "+ 버튼으로 수입·지출을 기록해 보세요.\n결제 알림을 켜 두면 자동으로 채워져요.",
                        )
                    } else {
                        EmptyState(
                            title = "${state.methodFilter?.label} 내역이 없어요",
                            message = "다른 결제수단을 골라 보세요.",
                            mascotSize = 96.dp,
                        )
                    }
                }
            }
            state.days.forEach { (date, list) ->
                item(key = "header-$date") {
                    DayHeader(formatDayHeader(date), list)
                }
                items(list, key = { it.transaction.id }) { item ->
                    TransactionRow(item, onClick = { onEdit(item.transaction.id) })
                }
            }
        }
    }
}

@Composable
private fun MethodFilterRow(selected: PaymentMethod?, onSelect: (PaymentMethod?) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("전체") })
        PaymentMethod.entries.forEach { method ->
            FilterChip(
                selected = selected == method,
                onClick = { onSelect(method) },
                label = { Text(method.label) },
            )
        }
    }
}

@Composable
private fun SummaryCard(summary: MonthlySummary, modifier: Modifier = Modifier) {
    // 피치 → 민트 그라데이션 카드
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(AppTheme.summaryStart, AppTheme.summaryEnd))),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            SummaryItem("수입", summary.income, IncomeColor)
            SummaryItem("지출", summary.expense, ExpenseColor)
            SummaryItem("합계", summary.balance, MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun SummaryItem(label: String, amount: Long, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(formatWon(amount), color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
    }
}
