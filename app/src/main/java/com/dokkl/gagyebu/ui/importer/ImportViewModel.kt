package com.dokkl.gagyebu.ui.importer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokkl.gagyebu.capture.AppSettings
import com.dokkl.gagyebu.capture.CaptureProcessor
import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.capture.CaptureResult
import com.dokkl.gagyebu.capture.ImportAnalyzer
import com.dokkl.gagyebu.capture.MessageSplitter
import com.dokkl.gagyebu.capture.ParsedPayment
import com.dokkl.gagyebu.capture.PaymentParser
import com.dokkl.gagyebu.capture.RawMessage
import com.dokkl.gagyebu.capture.SharedTextHolder
import com.dokkl.gagyebu.capture.SmsSource
import com.dokkl.gagyebu.domain.TransactionSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

/** 분석 결과 미리보기 */
data class ImportPreview(
    /** 어디서 왔는지 (화면 표시용): "문자 1,234건" / "붙여넣은 메시지 5건" */
    val scannedLabel: String,
    val payments: List<ParsedPayment>,
    /** 결제처럼 보이지만 인식하지 못한 문자 (화면에만 보여 주고 저장하지 않는다) */
    val missed: List<RawMessage> = emptyList(),
    /** 읽지 못한 저장소가 있을 때의 안내 */
    val note: String? = null,
    /** 채팅+ 카드 승인 메시지 한 건의 가공 전 원본. 형식을 알려 줄 때 복사한다 */
    val rcsSample: String? = null,
)

data class ImportResult(val saved: Int, val duplicates: Int, val cancellationsApplied: Int)

data class ImportUiState(
    val smsAvailable: Boolean = false,
    val smsPermission: String? = null,
    val from: LocalDate = defaultFrom(),
    val to: LocalDate = LocalDate.now(),
    val pasteText: String = "",
    val working: Boolean = false,
    val preview: ImportPreview? = null,
    val result: ImportResult? = null,
    val message: String? = null,
)

/** 기본 기간: 지난달 1일부터 오늘까지 (12/4 → 11/1 ~ 12/4) */
fun defaultFrom(today: LocalDate = LocalDate.now()): LocalDate = today.minusMonths(1).withDayOfMonth(1)

/** 내역 화면에서 한 달을 정리하고 다시 가져올 때의 기간: 그 달 1일부터 말일(이번 달이면 오늘)까지 */
fun monthRange(month: YearMonth, today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> =
    month.atDay(1) to minOf(month.atEndOfMonth(), today)

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val smsSource: SmsSource,
    private val parser: PaymentParser,
    private val processor: CaptureProcessor,
    private val settings: AppSettings,
    sharedTextHolder: SharedTextHolder,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val zone = ZoneId.systemDefault()
    private val _uiState = MutableStateFlow(
        // 내역 화면의 "이 달 다시 가져오기"로 오면 그 달 기간으로 시작한다
        savedStateHandle.get<String>("month")?.let(YearMonth::parse)?.let(::monthRange).let { range ->
            val base = ImportUiState(smsAvailable = smsSource.isAvailable, smsPermission = smsSource.permission)
            if (range == null) base else base.copy(from = range.first, to = range.second)
        },
    )
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    /** 내 카드에 등록한 결제수단 */
    val cardMethods: StateFlow<Map<String, PaymentMethod>> = settings.cardMethods

    fun setCardMethod(cardKey: String, method: PaymentMethod) = settings.setCardMethod(cardKey, method)

    init {
        // 문자 앱에서 공유로 들어오면 바로 분석한다 (화면이 열려 있는 동안 또 공유해도 받는다)
        viewModelScope.launch {
            sharedTextHolder.text.filterNotNull().collect {
                val shared = sharedTextHolder.consume() ?: return@collect
                _uiState.update { it.copy(pasteText = shared, working = false) }
                analyzePaste()
            }
        }
    }

    fun onFromChange(date: LocalDate) = _uiState.update {
        it.copy(from = date, to = maxOf(date, it.to), preview = null, result = null)
    }

    fun onToChange(date: LocalDate) = _uiState.update {
        it.copy(to = date, from = minOf(date, it.from), preview = null, result = null)
    }

    fun onPasteChange(text: String) = _uiState.update { it.copy(pasteText = text, preview = null, result = null) }

    fun onPermissionDenied() = _uiState.update {
        it.copy(message = "문자 읽기 권한이 없어 가져올 수 없어요. 붙여넣기로 가져오거나, 설정에서 권한을 허용해 주세요.")
    }

    fun dismissMessage() = _uiState.update { it.copy(message = null) }

    /** full 빌드: 기간 안의 문자를 읽어 결제 문자만 고른다 */
    fun scanSms() {
        val s = _uiState.value
        if (!s.smsAvailable || s.working) return
        val fromMillis = s.from.atStartOfDay(zone).toInstant().toEpochMilli()
        val toMillis = s.to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        run(
            scannedLabel = { messages ->
                // 종류별 건수: 채팅+가 0건이면 카드사 RCS 메시지를 못 읽고 있다는 단서가 된다
                "문자 ${"%,d".format(messages.size)}건(장문 ${"%,d".format(messages.count { it.isMms })}건, " +
                    "채팅+ ${"%,d".format(messages.count { it.isRcs })}건)"
            },
            note = { smsSource.lastNote },
        ) { smsSource.read(fromMillis, toMillis) }
    }

    /** 붙여넣거나 공유받은 텍스트를 메시지 단위로 나눠 분석한다 */
    fun analyzePaste() {
        val text = _uiState.value.pasteText
        if (text.isBlank() || _uiState.value.working) return
        run(scannedLabel = { messages -> "붙여넣은 메시지 ${messages.size}건" }) {
            MessageSplitter.split(text).map { RawMessage(it) }
        }
    }

    private fun run(
        scannedLabel: (List<RawMessage>) -> String,
        note: () -> String? = { null },
        load: suspend () -> List<RawMessage>,
    ) {
        _uiState.update { it.copy(working = true, preview = null, result = null) }
        viewModelScope.launch {
            val outcome = runCatching {
                val messages = load()
                val analysis = ImportAnalyzer.analyzeWithMisses(parser, messages, LocalDateTime.now())
                val sample = messages.lastOrNull { it.isRcs && it.original != null && it.original != it.body && "승인" in it.body }
                ImportPreview(scannedLabel(messages), analysis.payments, analysis.missed, note(), sample?.original)
            }
            _uiState.update {
                outcome.fold(
                    onSuccess = { preview -> it.copy(working = false, preview = preview) },
                    onFailure = { e -> it.copy(working = false, message = "가져오지 못했어요: ${e.message ?: e::class.simpleName}") },
                )
            }
        }
    }

    /** 미리보기의 결제를 시간순으로 확인 대기함에 저장한다 (중복은 건너뜀) */
    fun saveAll() {
        val preview = _uiState.value.preview ?: return
        if (_uiState.value.working) return
        _uiState.update { it.copy(working = true) }
        viewModelScope.launch {
            var saved = 0
            var duplicates = 0
            var applied = 0
            preview.payments.forEach { payment ->
                when (processor.save(payment, TransactionSource.IMPORT)) {
                    CaptureResult.SAVED, CaptureResult.CANCEL_PENDING -> saved++
                    CaptureResult.CANCEL_APPLIED -> applied++
                    CaptureResult.DUPLICATE -> duplicates++
                    else -> Unit
                }
            }
            _uiState.update {
                it.copy(working = false, preview = null, pasteText = "", result = ImportResult(saved, duplicates, applied))
            }
        }
    }
}
