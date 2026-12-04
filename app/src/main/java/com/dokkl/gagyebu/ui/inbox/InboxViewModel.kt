package com.dokkl.gagyebu.ui.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.data.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

    val items: StateFlow<List<TransactionWithCategory>> = repository.observePending()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun confirm(item: TransactionWithCategory) = viewModelScope.launch { repository.confirm(item.transaction) }

    fun dismiss(item: TransactionWithCategory) = viewModelScope.launch { repository.delete(item.transaction) }

    fun confirmAll() = viewModelScope.launch { repository.confirmAll(items.value.map { it.transaction }) }
}
