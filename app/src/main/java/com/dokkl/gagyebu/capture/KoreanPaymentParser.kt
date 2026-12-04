package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.TransactionType
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * 국내 카드사·은행 결제 알림용 범용 파서.
 *
 * 카드사마다 형식이 다르지만 대부분 "기관명 + 승인/출금/입금 + 금액 + MM/DD HH:mm + 가맹점" 구성이라
 * 키워드와 위치로 추정한다. 금액은 원화가 우선이고, 원화가 없으면 외화(해외 결제)만 기록한다. 특정 카드사가 자주 틀리면 그 카드사 전용 파서를 따로 만들어 앞에 두면 된다.
 */
class KoreanPaymentParser @Inject constructor() : PaymentParser {

    override fun parse(packageName: String, title: String?, text: String, postedAt: LocalDateTime): ParsedPayment? {
        val source = CaptureSources.find(packageName) ?: return null
        return parse(source.kind, source.label, title, text, postedAt)
    }

    override fun parse(
        kind: SourceKind,
        sourceLabel: String?,
        title: String?,
        text: String,
        postedAt: LocalDateTime,
    ): ParsedPayment? {
        val body = text.trim()
        if (body.isEmpty()) return null

        val institution = when (kind) {
            SourceKind.FINANCIAL_APP -> Institutions.find(title) ?: Institutions.find(body) ?: sourceLabel ?: return null
            SourceKind.SMS -> Institutions.find(body) ?: Institutions.find(title) ?: return null
            SourceKind.MESSENGER -> Institutions.find(title) ?: return null
        }

        if (IGNORE_KEYWORDS.any { body.contains(it) }) return null
        if (PAYMENT_KEYWORDS.none { body.contains(it) }) return null

        val amount = AmountExtractor.extract(body)
        val foreign = ForeignAmountExtractor.extract(body)
        if (amount == null && foreign == null) return null
        val isCancellation = AmountExtractor.isCancellation(body)
        val type = if (!isCancellation && body.contains("입금") && !body.contains("출금")) {
            TransactionType.INCOME
        } else {
            TransactionType.EXPENSE
        }

        val installmentMonths = InstallmentExtractor.extract(body)
        val timeMatch = DATE_TIME.find(body)
        return ParsedPayment(
            type = type,
            amount = amount,
            merchant = timeMatch?.let { extractMerchant(body.substring(it.range.last + 1)) },
            occurredAt = timeMatch?.let { toDateTime(it, postedAt) } ?: postedAt,
            isCancellation = isCancellation,
            institution = institution,
            rawText = body,
            foreign = foreign,
            installmentMonths = installmentMonths,
            paymentMethod = PaymentMethodDetector.detect(institution, body, installmentMonths),
        )
    }

    /** 시각 바로 뒤의 첫 줄을 가맹점으로 본다. "스타벅스강남 누적523,000원" → "스타벅스강남" */
    private fun extractMerchant(afterTime: String): String? {
        var line = afterTime.trimStart().lineSequence().firstOrNull() ?: return null
        MERCHANT_STOP_WORDS.forEach { stop ->
            val idx = line.indexOf(stop)
            if (idx >= 0) line = line.substring(0, idx)
        }
        return line.trim().trim('.', ',', '-', '|', '/').trim().take(30).ifEmpty { null }
    }

    /** 알림의 MM/DD HH:mm 에 연도를 붙인다. 1월에 받은 12/31 알림은 작년으로 본다. */
    private fun toDateTime(match: MatchResult, postedAt: LocalDateTime): LocalDateTime? {
        val (month, day, hour, minute) = match.destructured
        return runCatching {
            val candidate = LocalDateTime.of(postedAt.year, month.toInt(), day.toInt(), hour.toInt(), minute.toInt())
            if (candidate.isAfter(postedAt.plusDays(1))) candidate.minusYears(1) else candidate
        }.getOrNull()
    }

    companion object {
        private val DATE_TIME = Regex("""(\d{1,2})[/.-](\d{1,2})\s*(\d{1,2}):(\d{2})""")

        private val PAYMENT_KEYWORDS = listOf("승인", "결제", "사용", "출금", "입금", "취소", "이체")

        /**
         * 결제처럼 보이지만 기록하면 안 되는 알림.
         * - 카드대금 출금: 카드 사용 시점에 이미 지출로 잡혔으므로 또 잡으면 이중 계산
         * - 승인거절·실패, 광고, 인증번호
         */
        private val IGNORE_KEYWORDS = listOf(
            "카드대금", "결제대금", "카드값", "거절", "실패", "(광고)", "[광고]", "인증번호", "예정",
        )

        private val MERCHANT_STOP_WORDS = listOf("누적", "잔액", "사용가능", "일시불", "할부")
    }
}
