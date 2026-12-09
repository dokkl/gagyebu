package com.dokkl.gagyebu.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.capture.SmsSource
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.data.repository.ClearScope
import com.dokkl.gagyebu.data.repository.MonthClearPlan
import com.dokkl.gagyebu.data.repository.LedgerRepository
import com.dokkl.gagyebu.domain.MonthlySummary
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class TransactionsUiState(
    val month: YearMonth = YearMonth.now(),
    /** null = 전체 */
    val methodFilter: PaymentMethod? = null,
    val summary: MonthlySummary = MonthlySummary(),
    val days: List<Pair<LocalDate, List<TransactionWithCategory>>> = emptyList(),
)

/** "이 달 기록 정리" 확인 창. [plan] 이 null 이면 아직 세는 중 */
data class MonthClearDialog(
    val month: YearMonth,
    val scope: ClearScope = ClearScope.AUTO_ONLY,
    val plan: MonthClearPlan? = null,
    val working: Boolean = false,
)

/** 정리한 뒤 목록 위에 보여 주는 안내. 되돌리기용으로 지운 내역을 들고 있다 */
data class MonthClearedNotice(
    val month: YearMonth,
    val scope: ClearScope,
    val count: Int,
    val removed: List<TransactionEntity>,
    /** 되돌리기 결과 안내 (되돌린 뒤에만) */
    val restoredMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val repository: LedgerRepository,
    smsSource: SmsSource,
) : ViewModel() {

    /** 문자를 직접 읽을 수 있는 빌드(full)에서만 "문자 다시 가져오기"를 보여 준다 */
    val canReimport: Boolean = smsSource.isAvailable

    private val _clearDialog = MutableStateFlow<MonthClearDialog?>(null)
    val clearDialog: StateFlow<MonthClearDialog?> = _clearDialog.asStateFlow()

    private val _clearedNotice = MutableStateFlow<MonthClearedNotice?>(null)
    val clearedNotice: StateFlow<MonthClearedNotice?> = _clearedNotice.asStateFlow()

    private val month = MutableStateFlow(YearMonth.now())
    private val methodFilter = MutableStateFlow<PaymentMethod?>(null)

    val uiState: StateFlow<TransactionsUiState> = month
        .flatMapLatest { ym -> repository.observeTransactions(ym).map { ym to it } }
        .combine(methodFilter) { (ym, list), filter ->
            val filtered = if (filter == null) list else list.filter { it.transaction.paymentMethod == filter }
            TransactionsUiState(
                month = ym,
                methodFilter = filter,
                // 한 달치라 메모리에서 합계를 내도 충분하다. 결제수단 필터와 합계가 항상 일치한다.
                summary = MonthlySummary(
                    income = filtered.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount },
                    expense = filtered.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount },
                ),
                // 쿼리가 날짜 내림차순이므로 groupBy 결과도 그 순서를 유지한다
                days = filtered.groupBy { it.transaction.date }.toList(),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionsUiState())

    fun previousMonth() = month.update { it.minusMonths(1) }
    fun nextMonth() = month.update { it.plusMonths(1) }
    fun onMethodFilterChange(method: PaymentMethod?) = methodFilter.update { method }

    // ---------- 이 달 기록 정리 ----------

    fun openMonthClear() {
        _clearDialog.value = MonthClearDialog(month = month.value)
        recountClear()
    }

    fun onClearScopeChange(scope: ClearScope) {
        _clearDialog.update { it?.copy(scope = scope, plan = null) }
        recountClear()
    }

    fun dismissMonthClear() {
        _clearDialog.value = null
    }

    private fun recountClear() {
        val dialog = _clearDialog.value ?: return
        viewModelScope.launch {
            val plan = repository.planMonthClear(dialog.month, dialog.scope)
            // 세는 사이 범위를 바꿨으면 버린다
            _clearDialog.update { if (it?.month == dialog.month && it.scope == dialog.scope) it.copy(plan = plan) else it }
        }
    }

    fun confirmMonthClear() {
        val dialog = _clearDialog.value ?: return
        val plan = dialog.plan ?: return
        if (plan.isEmpty || dialog.working) return
        _clearDialog.value = dialog.copy(working = true)
        viewModelScope.launch {
            val removed = repository.clearMonth(plan)
            _clearedNotice.value = MonthClearedNotice(dialog.month, dialog.scope, plan.count, removed)
            _clearDialog.value = null
        }
    }

    fun undoMonthClear() {
        val notice = _clearedNotice.value ?: return
        if (notice.removed.isEmpty()) return
        viewModelScope.launch {
            val restored = repository.restore(notice.removed)
            val skipped = notice.removed.size - restored
            _clearedNotice.value = notice.copy(
                removed = emptyList(),
                restoredMessage = if (skipped == 0) "지운 기록을 되돌렸어요." else "되돌렸어요. 그 사이 다시 들어온 ${skipped}건은 그대로 두었어요.",
            )
        }
    }

    /** 다시 가져오기로 넘어가거나 닫으면 되돌리기는 더 할 수 없다 */
    fun dismissClearedNotice() {
        _clearedNotice.value = null
    }
}
