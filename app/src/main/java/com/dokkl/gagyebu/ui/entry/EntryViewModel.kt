package com.dokkl.gagyebu.ui.entry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.repository.LedgerRepository
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class EntryForm(
    val type: TransactionType = TransactionType.EXPENSE,
    /** 숫자만 저장한다. 화면 표시용 쉼표는 UI 에서 붙인다. */
    val amountText: String = "",
    val categoryId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val merchant: String = "",
    val memo: String = "",
    val error: String? = null,
    val done: Boolean = false,
)

data class EntryUiState(
    val form: EntryForm = EntryForm(),
    val categories: List<CategoryEntity> = emptyList(),
    val isEdit: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class EntryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: LedgerRepository,
) : ViewModel() {

    private val editId: Long = savedStateHandle.get<Long>("id") ?: -1L
    private var original: TransactionEntity? = null
    private val form = MutableStateFlow(EntryForm())

    private val categories = form
        .map { it.type }
        .distinctUntilChanged()
        .flatMapLatest { repository.observeCategories(it) }

    val uiState: StateFlow<EntryUiState> = combine(form, categories) { f, cats ->
        EntryUiState(form = f, categories = cats, isEdit = editId > 0)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EntryUiState(isEdit = editId > 0))

    init {
        if (editId > 0) {
            viewModelScope.launch {
                repository.findTransaction(editId)?.transaction?.let { tx ->
                    original = tx
                    form.value = EntryForm(
                        type = tx.type,
                        amountText = tx.amount.toString(),
                        categoryId = tx.categoryId,
                        date = tx.date,
                        merchant = tx.merchant.orEmpty(),
                        memo = tx.memo.orEmpty(),
                    )
                }
            }
        }
    }

    fun onTypeChange(type: TransactionType) = form.update {
        if (it.type == type) it else it.copy(type = type, categoryId = null, error = null)
    }

    fun onAmountChange(text: String) = form.update {
        it.copy(amountText = text.filter(Char::isDigit).trimStart('0').take(12), error = null)
    }

    fun onCategorySelect(id: Long) = form.update { it.copy(categoryId = id, error = null) }
    fun onDateChange(date: LocalDate) = form.update { it.copy(date = date) }
    fun onMerchantChange(text: String) = form.update { it.copy(merchant = text.take(50)) }
    fun onMemoChange(text: String) = form.update { it.copy(memo = text.take(200)) }

    fun save() {
        val f = form.value
        val amount = f.amountText.toLongOrNull()
        val categoryId = f.categoryId
        when {
            amount == null || amount <= 0 -> form.update { it.copy(error = "금액을 입력하세요") }
            categoryId == null -> form.update { it.copy(error = "카테고리를 선택하세요") }
            else -> viewModelScope.launch {
                val base = original ?: TransactionEntity(
                    type = f.type, amount = amount, categoryId = categoryId, date = f.date,
                )
                repository.save(
                    base.copy(
                        type = f.type,
                        amount = amount,
                        categoryId = categoryId,
                        date = f.date,
                        merchant = f.merchant.trim().ifEmpty { null },
                        memo = f.memo.trim().ifEmpty { null },
                        // 확인 대기 중이던 자동 인식 내역도 저장하면 확정된다
                        status = TransactionStatus.CONFIRMED,
                    ),
                )
                form.update { it.copy(done = true) }
            }
        }
    }

    fun delete() {
        val target = original ?: return
        viewModelScope.launch {
            repository.delete(target)
            form.update { it.copy(done = true) }
        }
    }
}
