package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.ai.AiAssist
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.repository.LedgerRepository
import com.dokkl.gagyebu.domain.TransactionSource
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

enum class CaptureResult { DISABLED, NOT_PAYMENT, DUPLICATE, SAVED, CANCEL_APPLIED, CANCEL_PENDING }

@Singleton
class CaptureProcessor @Inject constructor(
    private val parser: PaymentParser,
    private val repository: LedgerRepository,
    private val settings: AppSettings,
    private val aiAssist: AiAssist,
) {
    private val zone: ZoneId = ZoneId.systemDefault()

    suspend fun process(packageName: String, title: String?, text: String, postedAtMillis: Long): CaptureResult {
        if (!settings.captureEnabled.value) return CaptureResult.DISABLED
        val postedAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(postedAtMillis), zone)
        val parsed = parser.parse(packageName, title, text, postedAt)
            // 규칙으로 못 읽은 결제 알림은 기기 안 AI 로 한 번 더 읽어 본다 (설정에서 켠 경우만)
            ?: aiAssist.parseUnknown(packageName, title, text, postedAt)
            ?: return CaptureResult.NOT_PAYMENT
        return save(parsed, TransactionSource.NOTIFICATION)
    }

    /** 파싱된 결제를 확인 대기함에 저장한다. 실시간 알림과 가져오기가 같은 중복·취소 처리를 쓴다. */
    suspend fun save(parsed: ParsedPayment, source: TransactionSource): CaptureResult =
        if (parsed.isCancellation) saveCancellation(parsed, source) else savePending(parsed, source)

    private suspend fun savePending(parsed: ParsedPayment, source: TransactionSource): CaptureResult {
        val at = parsed.occurredAtMillis(zone)
        if (isDuplicate(parsed, at)) {
            return CaptureResult.DUPLICATE
        }
        // 규칙이 가맹점을 못 찾았으면 AI 에게 알림 글에서 찾게 한다 (설정에서 켠 경우만). 그래야 카테고리도 정할 수 있다
        val p = aiAssist.fillMerchant(parsed)
        var categoryId = repository.resolveCategoryId(p.merchant, p.type)
        var aiCategory = false
        // 규칙으로 못 정해 "기타"가 된 가맹점만 AI 에게 묻는다. 답은 추천일 뿐이고, 사용자가 확정해야 학습 규칙이 된다.
        if (repository.isFallbackCategory(categoryId, p.type)) {
            aiAssist.suggestCategory(p.merchant, repository.categoryNamesForSuggestion(p.type))
                ?.let { repository.findCategoryIdByName(it, p.type) }
                ?.let { categoryId = it; aiCategory = true }
        }
        val aiMark = when {
            p.aiParsed -> AI_PARSED
            p.aiMerchant -> AI_MERCHANT
            aiCategory -> AI_CATEGORY
            else -> null
        }
        val id = repository.insertCaptured(p.toEntity(categoryId, at, source).copy(aiAssist = aiMark))
        return if (id == -1L) CaptureResult.DUPLICATE else CaptureResult.SAVED
    }

    /**
     * 승인취소:
     * - 원거래가 아직 확인 대기 중이면 사용자가 볼 필요 없이 바로 지운다.
     * - 원거래가 이미 확정됐거나 못 찾으면 취소 내역을 확인 대기함에 넣는다. 확정하면 원거래와 함께 삭제된다.
     */
    private suspend fun saveCancellation(p: ParsedPayment, source: TransactionSource): CaptureResult {
        val at = p.occurredAtMillis(zone)
        if (isDuplicate(p, at)) return CaptureResult.DUPLICATE
        // 원화 금액이 없는 해외 결제 취소는 원거래를 금액으로 찾을 수 없다
        val original = p.amount?.let {
            repository.findCancelTarget(it, p.merchant, p.occurredAt.toLocalDate().minusDays(CANCEL_LOOKBACK_DAYS))
        }
        if (original != null && original.status == TransactionStatus.PENDING) {
            repository.delete(original)
            return CaptureResult.CANCEL_APPLIED
        }
        val categoryId = original?.categoryId ?: repository.resolveCategoryId(null, TransactionType.EXPENSE)
        val id = repository.insertCaptured(
            p.toEntity(categoryId, at, source).copy(cancelsTransactionId = original?.id, memo = "승인취소"),
        )
        return if (id == -1L) CaptureResult.DUPLICATE else CaptureResult.CANCEL_PENDING
    }

    private suspend fun isDuplicate(p: ParsedPayment, at: Long): Boolean = repository.existsSimilar(
        type = p.type,
        amount = p.amount ?: 0,
        isCancellation = p.isCancellation,
        foreignAmount = p.foreign?.amount?.toPlainString(),
        from = at - DUPLICATE_WINDOW_MS,
        to = at + DUPLICATE_WINDOW_MS,
    )

    private fun ParsedPayment.toEntity(categoryId: Long, at: Long, source: TransactionSource) = TransactionEntity(
        type = type,
        // 0 = 원화 미정 (해외 결제). 확인 대기함에서 원화를 입력해야 확정된다.
        amount = amount ?: 0,
        categoryId = categoryId,
        date = occurredAt.toLocalDate(),
        merchant = merchant,
        source = source,
        status = TransactionStatus.PENDING,
        rawText = rawText,
        dedupKey = dedupKey(),
        occurredAt = at,
        institution = institution,
        isCancellation = isCancellation,
        foreignCurrency = foreign?.currency,
        foreignAmount = foreign?.amount?.toPlainString(),
        installmentMonths = installmentMonths,
        paymentMethod = resolveMethod(settings.cardMethods.value),
    )

    companion object {
        const val AI_CATEGORY = "CATEGORY"
        const val AI_PARSED = "PARSED"
        const val AI_MERCHANT = "MERCHANT"

        /** 문자·앱 푸시·알림톡 사이 시각 차이 허용 범위 */
        private const val DUPLICATE_WINDOW_MS = 3 * 60 * 1000L
        private const val CANCEL_LOOKBACK_DAYS = 60L
    }
}
