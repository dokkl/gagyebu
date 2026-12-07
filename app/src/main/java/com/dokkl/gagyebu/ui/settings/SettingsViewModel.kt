package com.dokkl.gagyebu.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.ai.AiStatus
import com.dokkl.gagyebu.ai.OnDeviceAi
import kotlinx.coroutines.launch
import com.dokkl.gagyebu.capture.AppSettings
import com.dokkl.gagyebu.capture.PaymentParser
import com.dokkl.gagyebu.capture.SourceKind
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.ThemeMode
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.util.formatWon
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val appSettings: AppSettings,
    private val parser: PaymentParser,
    private val ai: OnDeviceAi,
) : ViewModel() {

    val aiEnabled: StateFlow<Boolean> = appSettings.aiEnabled

    private val _aiStatus = MutableStateFlow<AiStatus?>(null)

    /** 기기 안 AI 를 쓸 수 있는지. 확인 전에는 null */
    val aiStatus: StateFlow<AiStatus?> = _aiStatus.asStateFlow()

    init { refreshAiStatus() }

    fun refreshAiStatus() {
        viewModelScope.launch { _aiStatus.value = ai.status() }
    }

    fun setAiEnabled(value: Boolean) {
        appSettings.setAiEnabled(value)
        refreshAiStatus()
    }

    /** 모델 내려받기 (Android 시스템이 받는다. 수 GB 일 수 있어 와이파이 권장) */
    fun downloadAiModel() {
        if (_aiStatus.value == AiStatus.DOWNLOADING) return
        _aiStatus.value = AiStatus.DOWNLOADING
        viewModelScope.launch {
            ai.download()
            _aiStatus.value = ai.status()
        }
    }


    val captureEnabled: StateFlow<Boolean> = appSettings.captureEnabled
    val splitInstallments: StateFlow<Boolean> = appSettings.splitInstallments
    val themeMode: StateFlow<ThemeMode> = appSettings.themeMode
    val cardMethods: StateFlow<Map<String, PaymentMethod>> = appSettings.cardMethods

    fun setCardMethod(cardKey: String, method: PaymentMethod?) = appSettings.setCardMethod(cardKey, method)

    private val _testResult = MutableStateFlow<String?>(null)
    val testResult: StateFlow<String?> = _testResult.asStateFlow()

    fun setCaptureEnabled(value: Boolean) = appSettings.setCaptureEnabled(value)
    fun setSplitInstallments(value: Boolean) = appSettings.setSplitInstallments(value)
    fun setThemeMode(value: ThemeMode) = appSettings.setThemeMode(value)

    /** 알림 문구를 붙여넣어 파서가 어떻게 읽는지 확인한다. 아무것도 저장하지 않는다. */
    fun testParse(text: String) {
        val parsed = parser.parse(SourceKind.SMS, null, null, text, LocalDateTime.now())
        _testResult.value = if (parsed == null) {
            "결제 알림으로 인식되지 않았어요.\n(금융기관명, 승인·출금·입금 같은 키워드, ○○원 금액이 모두 있어야 해요)"
        } else {
            buildString {
                append(
                    when {
                        parsed.isCancellation -> "승인취소"
                        parsed.type == TransactionType.INCOME -> "수입"
                        else -> "지출"
                    },
                )
                append(" ${parsed.amount?.let(::formatWon) ?: "(원화 없음)"}\n")
                parsed.foreign?.let { append("해외 결제: ${it.currency} ${it.amount.toPlainString()}\n") }
                append("결제수단: ${parsed.paymentMethod?.label ?: "(판별 못 함)"}\n")
                parsed.installmentMonths?.let { append("할부: ${it}개월\n") }
                append("기관: ${parsed.institution}\n")
                append("가맹점: ${parsed.merchant ?: "(못 찾음)"}\n")
                append("시각: ${parsed.occurredAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}")
            }
        }
    }
}
