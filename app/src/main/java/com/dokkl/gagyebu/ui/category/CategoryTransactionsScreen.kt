package com.dokkl.gagyebu.ui.category

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.components.DayHeader
import com.dokkl.gagyebu.ui.components.MonthSelector
import com.dokkl.gagyebu.ui.components.TransactionRow
import com.dokkl.gagyebu.ui.theme.ExpenseColor
import com.dokkl.gagyebu.ui.theme.IncomeColor
import com.dokkl.gagyebu.util.formatDayHeader
import com.dokkl.gagyebu.util.formatWon

/** 통계에서 카테고리를 눌렀을 때: 그 카테고리의 월별 내역 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryTransactionsScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    viewModel: CategoryTransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val category = state.category

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(category?.name ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                MonthSelector(state.month, viewModel::previousMonth, viewModel::nextMonth)
                if (category != null) {
                    val isIncome = category.type == TransactionType.INCOME
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).background(Color(category.color), CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${category.name} 합계", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${state.days.sumOf { it.second.size }}건",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                formatWon(state.total),
                                color = if (isIncome) IncomeColor else ExpenseColor,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Spacer(Modifier.padding(top = 8.dp))
            }
            if (state.days.isEmpty()) {
                item {
                    Text(
                        "이 달에는 ${category?.name ?: "이 카테고리"} 내역이 없습니다.",
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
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
