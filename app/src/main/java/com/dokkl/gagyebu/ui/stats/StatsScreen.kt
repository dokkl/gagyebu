package com.dokkl.gagyebu.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.domain.CategorySum
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.components.DonutChart
import com.dokkl.gagyebu.ui.components.DonutSlice
import com.dokkl.gagyebu.ui.components.MonthSelector
import com.dokkl.gagyebu.ui.components.MonthlyBarChart
import com.dokkl.gagyebu.ui.components.TypeToggle
import com.dokkl.gagyebu.ui.theme.ExpenseColor
import com.dokkl.gagyebu.ui.theme.IncomeColor
import com.dokkl.gagyebu.util.formatWon

@Composable
fun StatsScreen(viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val typeLabel = if (state.type == TransactionType.EXPENSE) "지출" else "수입"

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            MonthSelector(state.month, viewModel::previousMonth, viewModel::nextMonth)
            TypeToggle(
                selected = state.type,
                onSelect = viewModel::onTypeChange,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                DonutChart(
                    slices = state.categorySums.map { DonutSlice(it.total, Color(it.color)) },
                    centerLabel = "총 $typeLabel",
                    centerValue = formatWon(state.total),
                )
            }
        }

        if (state.categorySums.isEmpty()) {
            item {
                Text(
                    "이 달의 $typeLabel 내역이 없습니다.",
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        items(state.categorySums, key = { it.categoryId }) { sum ->
            CategoryRow(sum, state.total)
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
private fun CategoryRow(sum: CategorySum, total: Long) {
    val ratio = if (total == 0L) 0f else sum.total.toFloat() / total
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(Color(sum.color), CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(sum.name, modifier = Modifier.weight(1f))
            Text(
                "${(ratio * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Text(formatWon(sum.total), fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { ratio },
            color = Color(sum.color),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
