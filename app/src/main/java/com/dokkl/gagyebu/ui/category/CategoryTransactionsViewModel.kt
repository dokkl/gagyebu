package com.dokkl.gagyebu.ui.category

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.data.repository.LedgerRepository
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

data class CategoryTransactionsUiState(
    val month: YearMonth = YearMonth.now(),
    val category: CategoryEntity? = null,
    val total: Long = 0,
    val days: List<Pair<LocalDate, List<TransactionWithCategory>>> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoryTransactionsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: LedgerRepository,
) : ViewModel() {

    private val categoryId: Long = checkNotNull(savedStateHandle.get<Long>("categoryId"))
    private val month = MutableStateFlow(
        savedStateHandle.get<String>("month")?.let(YearMonth::parse) ?: YearMonth.now(),
    )

    val uiState: StateFlow<CategoryTransactionsUiState> = combine(
        month.flatMapLatest { ym -> repository.observeTransactionsByCategory(categoryId, ym).map { ym to it } },
        repository.observeCategory(categoryId),
    ) { (ym, list), category ->
        CategoryTransactionsUiState(
            month = ym,
            category = category,
            total = list.sumOf { it.transaction.amount },
            days = list.groupBy { it.transaction.date }.toList(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryTransactionsUiState(month = month.value))

    fun previousMonth() = month.update { it.minusMonths(1) }
    fun nextMonth() = month.update { it.plusMonths(1) }
}
