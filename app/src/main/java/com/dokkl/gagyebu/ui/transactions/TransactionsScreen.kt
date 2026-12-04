package com.dokkl.gagyebu.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.domain.MonthlySummary
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.components.MonthSelector
import com.dokkl.gagyebu.ui.theme.ExpenseColor
import com.dokkl.gagyebu.ui.theme.IncomeColor
import com.dokkl.gagyebu.util.formatDayHeader
import com.dokkl.gagyebu.util.foreignLabel
import com.dokkl.gagyebu.util.formatWon
import com.dokkl.gagyebu.util.installmentLabel
import com.dokkl.gagyebu.util.paymentMethodLabel

@Composable
fun TransactionsScreen(
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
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
                    Text(
                        if (state.methodFilter == null) "이번 달 내역이 없습니다.\n+ 버튼으로 수입·지출을 기록해 보세요."
                        else "이번 달 ${state.methodFilter?.label} 내역이 없습니다.",
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
    Card(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            SummaryItem("수입", summary.income, IncomeColor)
            SummaryItem("지출", summary.expense, ExpenseColor)
            SummaryItem("합계", summary.balance, MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun SummaryItem(label: String, amount: Long, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(formatWon(amount), color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DayHeader(title: String, list: List<TransactionWithCategory>) {
    val dayExpense = list.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount }
    Column {
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            if (dayExpense > 0) {
                Text("-${formatWon(dayExpense)}", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TransactionRow(item: TransactionWithCategory, onClick: () -> Unit) {
    val tx = item.transaction
    val isIncome = tx.type == TransactionType.INCOME
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).background(Color(item.category.color), CircleShape))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tx.merchant ?: item.category.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                item.category.name.takeIf { tx.merchant != null },
                tx.paymentMethodLabel(),
                tx.installmentLabel(),
                tx.foreignLabel(),
                tx.memo,
            )
                .joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = (if (isIncome) "+" else "-") + formatWon(tx.amount),
            color = if (isIncome) IncomeColor else ExpenseColor,
            fontWeight = FontWeight.Medium,
        )
    }
}
