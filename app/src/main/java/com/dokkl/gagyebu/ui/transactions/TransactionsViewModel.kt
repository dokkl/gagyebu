package com.dokkl.gagyebu.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.data.local.TransactionWithCategory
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
import kotlinx.coroutines.flow.update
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

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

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
}
