package com.dokkl.gagyebu.ai

import com.dokkl.gagyebu.capture.AppSettings
import com.dokkl.gagyebu.capture.CaptureSources
import com.dokkl.gagyebu.capture.ImportAnalyzer
import com.dokkl.gagyebu.capture.Institutions
import com.dokkl.gagyebu.capture.KoreanPaymentParser
import com.dokkl.gagyebu.capture.ParsedPayment
import com.dokkl.gagyebu.capture.PaymentMethodDetector
import com.dokkl.gagyebu.capture.SourceKind
import com.dokkl.gagyebu.domain.TransactionType
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 규칙으로 안 되는 곳에서만 기기 안 AI 의 도움을 받는다.
 * - 설정에서 켜야 하고(기본 꺼짐), 모델을 쓸 수 있는 기기여야 한다
 * - 결과는 항상 확인 대기함을 거친다. 사용자가 확정하기 전에는 통계에 들어가지 않는다
 */
@Singleton
class AiAssist @Inject constructor(
    private val ai: OnDeviceAi,
    private val settings: AppSettings,
) {
    /** 같은 가맹점을 여러 번 묻지 않는다 (가져오기에서 같은 가게가 수십 번 나온다). 값이 ""이면 "모름" */
    private val categoryCache = ConcurrentHashMap<String, String>()

    private suspend fun ready(): Boolean = settings.aiEnabled.value && ai.status() == AiStatus.AVAILABLE

    /** 키워드·학습 규칙으로 못 정한 가맹점의 카테고리 추천. [categories] 중 하나의 이름 또는 null */
    suspend fun suggestCategory(merchant: String?, categories: List<String>): String? {
        if (merchant.isNullOrBlank() || categories.isEmpty() || !ready()) return null
        val cached = categoryCache[merchant]
        if (cached != null) return cached.ifEmpty { null }
        val answer = ai.generate(AiCategoryPrompt.build(merchant, categories)) ?: return null // 실패는 캐시하지 않는다
        val picked = AiCategoryPrompt.parse(answer, categories)
        categoryCache[merchant] = picked.orEmpty()
        return picked
    }

    /**
     * 규칙으로 금액은 읽었지만 가맹점이 비었을 때, AI 에게 알림 글에서 가맹점만 찾게 한다.
     * 답은 아래를 모두 만족할 때만 쓴다 (아니면 [payment] 그대로):
     * - 알림 글에 실제로 있는 글자다 (AiPaymentPrompt 가 검사)
     * - AI 가 읽은 금액이 규칙이 읽은 금액과 같다 (다르면 다른 줄을 읽은 것)
     * - 카드사·은행 이름이 아니다
     */
    suspend fun fillMerchant(payment: ParsedPayment): ParsedPayment {
        if (payment.merchant != null || !ready()) return payment
        val extracted = AiPaymentPrompt.parse(ai.generate(AiPaymentPrompt.build(payment.rawText)), payment.rawText)
            ?: return payment
        if (payment.amount != null && extracted.amount != payment.amount) return payment
        val merchant = extracted.merchant?.takeIf { Institutions.find(it) == null } ?: return payment
        return payment.copy(merchant = merchant, aiMerchant = true)
    }

    /**
     * 규칙 파서가 못 읽은 알림을 AI 로 읽는다. 아래를 모두 만족할 때만 시도한다:
     * - 허용 목록에 있는 앱의 알림이고 금융기관을 알 수 있다 (문자·메신저는 글에 기관명이 있어야 한다)
     * - 금액과 결제 낱말이 있어 결제처럼 보인다
     * - 광고·결제 예정·카드대금처럼 규칙상 기록하지 않기로 한 알림이 아니다
     */
    suspend fun parseUnknown(packageName: String, title: String?, text: String, postedAt: LocalDateTime): ParsedPayment? {
        val source = CaptureSources.find(packageName) ?: return null
        val body = listOfNotNull(title?.trim()?.takeIf { source.kind == SourceKind.FINANCIAL_APP && it.isNotEmpty() }, text.trim())
            .joinToString("\n")
        val institution = when (source.kind) {
            SourceKind.FINANCIAL_APP -> Institutions.find(title) ?: Institutions.find(text) ?: source.label
            SourceKind.SMS -> Institutions.find(text) ?: Institutions.find(title)
            SourceKind.MESSENGER -> Institutions.find(title)
        } ?: return null
        if (!ImportAnalyzer.looksLikePayment(body) || KoreanPaymentParser.isIgnored(body)) return null
        if (!ready()) return null

        val extracted = AiPaymentPrompt.parse(ai.generate(AiPaymentPrompt.build(body)), body) ?: return null
        return ParsedPayment(
            type = if (extracted.isIncome && !extracted.isCancellation) TransactionType.INCOME else TransactionType.EXPENSE,
            amount = extracted.amount,
            merchant = extracted.merchant,
            occurredAt = postedAt,
            isCancellation = extracted.isCancellation,
            institution = institution,
            rawText = body,
            paymentMethod = PaymentMethodDetector.detect(institution, body, null),
            aiParsed = true,
        )
    }
}
