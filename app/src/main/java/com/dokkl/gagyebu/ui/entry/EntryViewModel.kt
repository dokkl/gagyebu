package com.dokkl.gagyebu.ui.entry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.repository.LedgerRepository
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.util.foreignLabel
import com.dokkl.gagyebu.util.installmentLabel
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
    /** 할부 개월 수. null = 일시불 */
    val installmentMonths: Int? = null,
    val paymentMethod: PaymentMethod? = null,
    val error: String? = null,
    val done: Boolean = false,
)

data class EntryUiState(
    val form: EntryForm = EntryForm(),
    val categories: List<CategoryEntity> = emptyList(),
    val isEdit: Boolean = false,
    /** 해외 결제 안내 (예: "USD 12.99") */
    val foreignLabel: String? = null,
    /** 이미 매월 나눠 기록된 할부의 한 회차면 개월 수를 바꿀 수 없다 (예: "할부 2/3") */
    val lockedInstallmentLabel: String? = null,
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
    private val loaded = MutableStateFlow<TransactionEntity?>(null)

    private val categories = form
        .map { it.type }
        .distinctUntilChanged()
        .flatMapLatest { repository.observeCategories(it) }

    val uiState: StateFlow<EntryUiState> = combine(form, categories, loaded) { f, cats, tx ->
        EntryUiState(
            form = f,
            categories = cats,
            isEdit = editId > 0,
            foreignLabel = tx?.foreignLabel(),
            lockedInstallmentLabel = tx?.takeIf { it.installmentIndex != null }?.installmentLabel(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EntryUiState(isEdit = editId > 0))

    init {
        if (editId > 0) {
            viewModelScope.launch {
                repository.findTransaction(editId)?.transaction?.let { tx ->
                    original = tx
                    loaded.value = tx
                    form.value = EntryForm(
                        type = tx.type,
                        // 0 은 해외 결제의 "원화 미정" 이므로 빈칸으로 보여준다
                        amountText = if (tx.amount == 0L) "" else tx.amount.toString(),
                        installmentMonths = tx.installmentMonths,
                        paymentMethod = tx.paymentMethod,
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
        if (it.type == type) it else it.copy(type = type, categoryId = null, installmentMonths = null, paymentMethod = null, error = null)
    }

    fun onAmountChange(text: String) = form.update {
        it.copy(amountText = text.filter(Char::isDigit).trimStart('0').take(12), error = null)
    }

    fun onCategorySelect(id: Long) = form.update { it.copy(categoryId = id, error = null) }
    fun onDateChange(date: LocalDate) = form.update { it.copy(date = date) }
    fun onMerchantChange(text: String) = form.update { it.copy(merchant = text.take(50)) }
    fun onMemoChange(text: String) = form.update { it.copy(memo = text.take(200)) }
    fun onInstallmentChange(months: Int?) = form.update { it.copy(installmentMonths = months) }

    /** 할부는 신용카드만 가능하므로 다른 결제수단을 고르면 일시불로 되돌린다 */
    fun onPaymentMethodChange(method: PaymentMethod?) = form.update {
        it.copy(
            paymentMethod = method,
            installmentMonths = if (method == null || method == PaymentMethod.CREDIT_CARD) it.installmentMonths else null,
        )
    }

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
                        paymentMethod = f.paymentMethod,
                        // 이미 나눠 기록된 회차는 원래 값을 유지한다
                        installmentMonths = when {
                            base.installmentIndex != null -> base.installmentMonths
                            f.type == TransactionType.EXPENSE -> f.installmentMonths
                            else -> null
                        },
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
