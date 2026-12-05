package com.dokkl.gagyebu.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.capture.SharedTextHolder
import com.dokkl.gagyebu.data.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AppNavViewModel @Inject constructor(
    repository: LedgerRepository,
    sharedTextHolder: SharedTextHolder,
) : ViewModel() {
    /** 공유로 받은 텍스트 (가져오기 화면으로 이동하는 신호) */
    val sharedText: StateFlow<String?> = sharedTextHolder.text

    /** 하단 탭 배지용 확인 대기 건수 */
    val pendingCount: StateFlow<Int> = repository.observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
