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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.dokkl.gagyebu.data.repository.ClearScope
import com.dokkl.gagyebu.util.formatYearMonth
import java.time.YearMonth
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
    onReimport: (YearMonth) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clearDialog by viewModel.clearDialog.collectAsStateWithLifecycle()
    val clearedNotice by viewModel.clearedNotice.collectAsStateWithLifecycle()

    clearDialog?.let { dialog ->
        MonthClearDialogView(
            dialog = dialog,
            onScopeChange = viewModel::onClearScopeChange,
            onConfirm = viewModel::confirmMonthClear,
            onDismiss = viewModel::dismissMonthClear,
        )
    }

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
                Box(Modifier.fillMaxWidth()) {
                    MonthSelector(state.month, viewModel::previousMonth, viewModel::nextMonth)
                    MonthMenu(onClearMonth = viewModel::openMonthClear, modifier = Modifier.align(Alignment.CenterEnd))
                }
                clearedNotice?.let { notice ->
                    ClearedNoticeCard(
                        notice = notice,
                        canReimport = viewModel.canReimport,
                        onUndo = viewModel::undoMonthClear,
                        onReimport = {
                            viewModel.dismissClearedNotice()
                            onReimport(notice.month)
                        },
                        onDismiss = viewModel::dismissClearedNotice,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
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

/** 월 옆 ⋮ 메뉴. 보고 있는 달에 대한 작업만 둔다 */
@Composable
private fun MonthMenu(onClearMonth: () -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "이 달 메뉴")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("이 달 기록 정리") },
                onClick = {
                    open = false
                    onClearMonth()
                },
            )
        }
    }
}

@Composable
private fun MonthClearDialogView(
    dialog: MonthClearDialog,
    onScopeChange: (ClearScope) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val plan = dialog.plan
    AlertDialog(
        onDismissRequest = { if (!dialog.working) onDismiss() },
        title = { Text("${formatYearMonth(dialog.month)} 기록 정리") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ScopeOption(
                    selected = dialog.scope == ClearScope.AUTO_ONLY,
                    title = "자동으로 들어온 기록만 (추천)",
                    description = "결제 알림·문자 가져오기로 들어온 기록이에요. 직접 입력한 기록은 남겨요.",
                    onClick = { onScopeChange(ClearScope.AUTO_ONLY) },
                )
                ScopeOption(
                    selected = dialog.scope == ClearScope.ALL,
                    title = "직접 입력한 기록까지 모두",
                    description = "직접 입력한 기록은 다시 가져올 수 없어요.",
                    onClick = { onScopeChange(ClearScope.ALL) },
                )
                Spacer(Modifier.height(8.dp))
                when {
                    plan == null -> CircularProgressIndicator(Modifier.padding(8.dp))
                    plan.isEmpty -> Text("지울 기록이 없어요.", style = MaterialTheme.typography.bodyMedium)
                    else -> {
                        Text(
                            buildString {
                                append("${plan.count}건을 지워요")
                                if (plan.pendingCount > 0) append(" (확인 대기 ${plan.pendingCount}건 포함)")
                                append(".")
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            listOfNotNull(
                                "지출 ${formatWon(plan.expense)}".takeIf { plan.expense > 0 },
                                "수입 ${formatWon(plan.income)}".takeIf { plan.income > 0 },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (plan.installmentGroupIds.isNotEmpty()) {
                            Text(
                                "이 달에 산 할부 ${plan.installmentGroupIds.size}건은 다른 달 회차도 함께 지워요.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text(
                            "가맹점별 카테고리 설정은 그대로 남아요. 지운 뒤 바로 되돌릴 수 있어요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = plan != null && !plan.isEmpty && !dialog.working) {
                Text("지우기", color = if (plan != null && !plan.isEmpty) MaterialTheme.colorScheme.error else Color.Unspecified)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !dialog.working) { Text("취소") }
        },
    )
}

@Composable
private fun ScopeOption(selected: Boolean, title: String, description: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 정리한 뒤 목록 위에 남는 안내. 닫거나 다시 가져오기로 넘어가기 전까지 되돌릴 수 있다 */
@Composable
private fun ClearedNoticeCard(
    notice: MonthClearedNotice,
    canReimport: Boolean,
    onUndo: () -> Unit,
    onReimport: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp)) {
            val what = if (notice.scope == ClearScope.AUTO_ONLY) "자동 기록" else "기록"
            Text(
                notice.restoredMessage ?: "${formatYearMonth(notice.month)} $what ${notice.count}건을 지웠어요.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (notice.removed.isNotEmpty()) {
                    TextButton(onClick = onUndo) { Text("되돌리기") }
                }
                if (canReimport && notice.restoredMessage == null) {
                    TextButton(onClick = onReimport) { Text("문자 다시 가져오기") }
                }
                TextButton(onClick = onDismiss) { Text("닫기") }
            }
        }
    }
}
