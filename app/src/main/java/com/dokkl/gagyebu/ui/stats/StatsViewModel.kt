package com.dokkl.gagyebu.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.data.repository.LedgerRepository
import com.dokkl.gagyebu.domain.CategorySum
import com.dokkl.gagyebu.domain.MethodSum
import com.dokkl.gagyebu.domain.MonthTotal
import com.dokkl.gagyebu.domain.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.YearMonth
import javax.inject.Inject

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

    fun previousMonth() = filter.update { (m, t) -> m.minusMonths(1) to t }
    fun nextMonth() = filter.update { (m, t) -> m.plusMonths(1) to t }
    fun onTypeChange(type: TransactionType) = filter.update { (m, _) -> m to type }
}
