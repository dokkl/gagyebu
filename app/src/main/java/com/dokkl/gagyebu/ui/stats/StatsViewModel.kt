package com.dokkl.gagyebu.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.data.repository.LedgerRepository
import com.dokkl.gagyebu.domain.CategorySum
import com.dokkl.gagyebu.domain.MethodSum
import com.dokkl.gagyebu.domain.MonthTotal
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.capture.AppSettings
import com.dokkl.gagyebu.domain.insight.DuplicateDetector
import com.dokkl.gagyebu.domain.insight.DuplicateSuspect
import com.dokkl.gagyebu.domain.insight.InsightTx
import com.dokkl.gagyebu.domain.insight.MonthlyReport
import com.dokkl.gagyebu.domain.insight.MonthlyReportBuilder
import com.dokkl.gagyebu.domain.insight.RecurringDetector
import com.dokkl.gagyebu.domain.insight.RecurringExpense
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** 저금이 리포트: 숫자 분석 결과 (기기 안에서만 계산) */
data class InsightsUiState(
    val report: MonthlyReport? = null,
    val recurring: List<RecurringExpense> = emptyList(),
    val duplicates: List<DuplicateSuspect> = emptyList(),
)

data class StatsUiState(
    val month: YearMonth = YearMonth.now(),
    val type: TransactionType = TransactionType.EXPENSE,
    val categorySums: List<CategorySum> = emptyList(),
    val methodSums: List<MethodSum> = emptyList(),
    val trend: List<MonthTotal> = emptyList(),
) {
    val total: Long get() = categorySums.sumOf { it.total }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repository: LedgerRepository,
    private val settings: AppSettings,
) : ViewModel() {

    private val filter = MutableStateFlow(YearMonth.now() to TransactionType.EXPENSE)

    val uiState: StateFlow<StatsUiState> = filter
        .flatMapLatest { (month, type) ->
            combine(
                repository.observeCategorySums(type, month),
                repository.observeMethodSums(type, month),
                repository.observeMonthTotals(type, month),
            ) { sums, methods, trend -> StatsUiState(month, type, sums, methods, trend) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    val insights: StateFlow<InsightsUiState> = filter
        .map { it.first }
        .distinctUntilChanged()
        .flatMapLatest { month ->
            // 반복 지출을 찾으려면 몇 달 치가 필요하다
            val from = month.minusMonths(INSIGHT_MONTHS - 1).atDay(1)
            combine(
                repository.observeExpensesForInsights(from, month.atEndOfMonth()),
                settings.dismissedDuplicates,
            ) { txs, dismissed -> buildInsights(month, txs, dismissed, LocalDate.now()) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())

    fun dismissDuplicate(suspect: DuplicateSuspect) = settings.dismissDuplicate(suspect.key)

    fun previousMonth() = filter.update { (m, t) -> m.minusMonths(1) to t }
    fun nextMonth() = filter.update { (m, t) -> m.plusMonths(1) to t }
    fun onTypeChange(type: TransactionType) = filter.update { (m, _) -> m to type }

    private companion object {
        const val INSIGHT_MONTHS = 6L
    }
}

internal fun buildInsights(month: YearMonth, txs: List<InsightTx>, dismissed: Set<String>, today: LocalDate): InsightsUiState {
    val thisMonth = txs.filter { YearMonth.from(it.date) == month }
    val prevMonth = txs.filter { YearMonth.from(it.date) == month.minusMonths(1) }
    // 지난 달을 볼 때는 그 달 말일을 "오늘"로 보고 반복 지출을 찾는다
    val reference = minOf(today, month.atEndOfMonth())
    return InsightsUiState(
        report = MonthlyReportBuilder.build(month, thisMonth, prevMonth, today),
        recurring = RecurringDetector.detect(txs.filter { !it.date.isAfter(reference) }, reference),
        duplicates = DuplicateDetector.detect(thisMonth, dismissed),
    )
}
