package com.dokkl.gagyebu.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.dokkl.gagyebu.ai.AiCategoryPrompt
import com.dokkl.gagyebu.ai.AiStatus
import com.dokkl.gagyebu.ai.LocalModel
import com.dokkl.gagyebu.ai.LocalModelImporter
import com.dokkl.gagyebu.data.repository.LedgerRepository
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
    private val localModel: LocalModel,
    private val importer: LocalModelImporter,
    private val repository: LedgerRepository,
) : ViewModel() {

    /** 모델 파일을 직접 불러와 쓰는 기능이 이 빌드에 있는지 (full 빌드만) */
    val localModelSupported: Boolean = localModel.isSupported

    private val _localModelName = MutableStateFlow(localModel.modelName())
    val localModelName: StateFlow<String?> = _localModelName.asStateFlow()

    /** 모델 불러오기·AI 테스트의 진행 상황이나 결과 문구 */
    private val _localModelMessage = MutableStateFlow<String?>(null)
    val localModelMessage: StateFlow<String?> = _localModelMessage.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    fun importLocalModel(uri: Uri) {
        if (_aiBusy.value) return
        _aiBusy.value = true
        viewModelScope.launch {
            var lastShown = 0L
            val result = importer.import(uri) { copied, total ->
                if (copied - lastShown >= PROGRESS_STEP) {
                    lastShown = copied
                    _localModelMessage.value =
                        "복사하고 있어요… ${copied / MB}MB" + if (total > 0) " / ${total / MB}MB" else ""
                }
            }
            _localModelMessage.value = when (result) {
                is LocalModelImporter.Result.Done -> "모델을 불러왔어요. 아래에서 테스트해 보세요."
                is LocalModelImporter.Result.Failed -> result.reason
            }
            _localModelName.value = localModel.modelName()
            _aiStatus.value = ai.status()
            _aiBusy.value = false
        }
    }

    fun deleteLocalModel() {
        localModel.delete()
        _localModelName.value = null
        _localModelMessage.value = "모델을 지웠어요."
        refreshAiStatus()
    }

    /** 가맹점 이름으로 카테고리 추천을 시험해 본다. 걸린 시간과 모델의 답을 그대로 보여 준다 (저장하지 않음) */
    fun testAiCategory(merchant: String) {
        if (merchant.isBlank() || _aiBusy.value) return
        _aiBusy.value = true
        _localModelMessage.value = "AI가 생각하고 있어요… (처음에는 모델을 여느라 더 걸려요)"
        viewModelScope.launch {
            val categories = repository.categoryNamesForSuggestion(TransactionType.EXPENSE)
            val started = System.currentTimeMillis()
            val answer = ai.generate(AiCategoryPrompt.build(merchant.trim(), categories))
            val seconds = (System.currentTimeMillis() - started) / 1000.0
            val picked = AiCategoryPrompt.parse(answer, categories)
            _localModelMessage.value = buildString {
                append("추천: ${picked ?: "(못 고름)"}\n")
                append("모델의 답: ${answer?.trim()?.take(80) ?: "(답 없음: 모델을 열지 못했거나 시간이 초과됐어요)"}\n")
                if (answer == null) {
                    append("모델 파일 크기: ${localModel.modelSize() / MB}MB\n")
                    localModel.lastError()?.let { append("오류: $it\n") }
                }
                append("걸린 시간: ${"%.1f".format(seconds)}초")
            }
            _aiBusy.value = false
        }
    }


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

    private companion object {
        const val MB = 1024 * 1024L
        const val PROGRESS_STEP = 20 * MB
    }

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
