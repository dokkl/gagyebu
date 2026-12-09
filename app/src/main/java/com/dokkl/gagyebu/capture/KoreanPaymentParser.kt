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
        val text0 = text.trim()
        if (text0.isEmpty()) return null
        // 금융 앱 푸시는 금액이나 "결제"를 제목에 두는 경우가 많다 (예: 토스 "5,500원 결제").
        // 문자·알림톡은 제목이 발신번호·채널명이라 본문만 본다.
        val titleText = title?.trim().orEmpty()
        val body = if (kind == SourceKind.FINANCIAL_APP && titleText.isNotEmpty() && !text0.contains(titleText)) {
            "$titleText\n$text0"
        } else {
            text0
        }

        val institution = when (kind) {
            SourceKind.FINANCIAL_APP -> Institutions.find(title) ?: Institutions.find(body) ?: sourceLabel ?: return null
            SourceKind.SMS -> Institutions.find(body) ?: Institutions.find(title) ?: return null
            SourceKind.MESSENGER -> Institutions.find(title) ?: return null
        }

        if (isIgnored(body)) return null
        if (PAYMENT_KEYWORDS.none { body.contains(it) }) return null

        val amount = AmountExtractor.extract(body)
        val foreign = ForeignAmountExtractor.extract(body)
        if (amount == null && foreign == null) return null
        val isCancellation = AmountExtractor.isCancellation(body)
        // 제목이 "입출금 알림"처럼 둘 다 담는 경우가 있어, 입금·출금은 본문에 있으면 본문으로 판단한다
        // "입출금통장", "입출금 알림"의 "입출금"은 방향이 아니므로 빼고 본다
        val flowBody = body.replace("입출금", "")
        val flowText0 = text0.replace("입출금", "")
        val flowText = if (flowText0.contains("입금") || flowText0.contains("출금")) flowText0 else flowBody
        val type = if (!isCancellation && flowText.contains("입금") && !flowText.contains("출금")) {
            TransactionType.INCOME
        } else {
            TransactionType.EXPENSE
        }

        val installmentMonths = InstallmentExtractor.extract(body)
        val timeMatch = DATE_TIME.find(body)
        return ParsedPayment(
            type = type,
            amount = amount,
            // "사용처 한국공항공사김포"처럼 항목 이름이 붙은 형식(RCS 카드 메시지)이 가장 정확하다
            merchant = labeledMerchant(body)
                ?: timeMatch?.let { extractMerchant(body.substring(it.range.last + 1)) }
                ?: merchantWithoutTime(kind, body),
            occurredAt = timeMatch?.let { toDateTime(it, postedAt) } ?: postedAt,
            isCancellation = isCancellation,
            institution = institution,
            rawText = body,
            foreign = foreign,
            installmentMonths = installmentMonths,
            paymentMethod = PaymentMethodDetector.detect(institution, body, installmentMonths),
            cardId = CardIdExtractor.extract(body),
        )
    }

    /**
     * 항목 이름이 붙은 형식에서 가맹점을 찾는다. 여러 줄("사용처\n스타벅스")과 한 줄("사용처 스타벅스 거래시간 …") 모두.
     * 하나카드 등의 RCS 카드 메시지: 승인 / 금액 45,000원 / 카드 하나0*5* / 사용처 한국공항공사김포 / 거래시간 12/02 23:02
     */
    private fun labeledMerchant(body: String): String? =
        MERCHANT_LABEL.find(body)?.groupValues?.get(1)?.let { value ->
            val cut = NEXT_LABEL.find(value)?.range?.first ?: value.length
            value.substring(0, cut).trim().trim(':', '.', ',', '-', '|').trim().take(30).ifEmpty { null }
        }

    /** 시각 바로 뒤의 첫 줄을 가맹점으로 본다. "스타벅스강남 누적523,000원" → "스타벅스강남" */
    private fun extractMerchant(afterTime: String): String? =
        afterTime.trimStart().lineSequence()
            .take(MERCHANT_LOOKAHEAD_LINES)
            .map { raw -> cutAtStopWords(raw).trim().trim('.', ',', '-', '|', '/').trim().take(30) }
            // "출금 3,250,000원"처럼 거래 종류·금액뿐인 줄은 가맹점이 아니다
            .firstOrNull { it.isNotEmpty() && !NOT_MERCHANT_LINE.matches(it) }

    /**
     * 시각이 없는 앱 푸시용. 카드 앱 푸시는 보통 시각 없이 짧게 온다.
     * - "스타벅스에서 5,500원 결제했어요" → "에서" 앞
     * - "5,500원 결제 | 스타벅스" / 제목 "스타벅스", 본문 "토스뱅크 체크카드 5,500원 결제" →
     *   줄이나 | 로 나눈 조각 중 금액·결제 문구·카드 이름이 아닌 첫 조각
     */
    private fun merchantWithoutTime(kind: SourceKind, body: String): String? {
        AT_MERCHANT.find(body)?.let { m -> clean(m.groupValues[1])?.let { return it } }
        if (kind != SourceKind.FINANCIAL_APP) return null
        return body.split('\n', '|', '·', '/')
            // "장보기좋은날 잔액 3,805,081원"처럼 가맹점 뒤에 잔액이 붙어 오면 잔액 앞까지만 본다
            .map { transferCounterparty(cutAtStopWords(it)).trim() }
            .firstOrNull { seg ->
                seg.isNotEmpty() &&
                    AmountExtractor.extract(seg) == null &&
                    seg.count(Char::isDigit) < 4 && // 카드번호·시각 조각
                    PAYMENT_KEYWORDS.none { seg.contains(it) } &&
                    NOT_MERCHANT_WORDS.none { seg.contains(it) } &&
                    Institutions.find(seg) == null
            }
            ?.let { clean(it) }
    }

    /**
     * 이체 알림 "홍길동 → 입출금통장(1251)" / "입출금통장(1251) → 김철수" 에서 내 계좌가 아닌 쪽(상대)을 고른다.
     * 화살표가 없으면 그대로 둔다.
     */
    private fun transferCounterparty(segment: String): String {
        val sides = segment.split("→", "->").map { it.trim() }
        if (sides.size != 2) return segment
        return sides.firstOrNull { side -> side.isNotEmpty() && MY_ACCOUNT.none { side.contains(it) } } ?: segment
    }

    private fun cutAtStopWords(text: String): String =
        MERCHANT_STOP_WORDS.fold(text) { line, stop ->
            val idx = line.indexOf(stop)
            if (idx >= 0) line.substring(0, idx) else line
        }

    private fun clean(s: String): String? = s.trim().trim('.', ',', '-', '|', '/', '[', ']').trim().take(30).ifEmpty { null }

    /** 알림의 MM/DD HH:mm 에 연도를 붙인다. 1월에 받은 12/31 알림은 작년으로 본다. */
    private fun toDateTime(match: MatchResult, postedAt: LocalDateTime): LocalDateTime? {
        val (month, day, hour, minute) = match.destructured
        return runCatching {
            val candidate = LocalDateTime.of(postedAt.year, month.toInt(), day.toInt(), hour.toInt(), minute.toInt())
            if (candidate.isAfter(postedAt.plusDays(1))) candidate.minusYears(1) else candidate
        }.getOrNull()
    }

    companion object {
        /** 결제처럼 보여도 기록하지 않기로 한 알림인지 (광고, 카드대금, 결제 예정, 상품권 사용 등) */
        fun isIgnored(body: String): Boolean {
            val text = body.replace(BENEFIT_ESTIMATE, "")
            return IGNORE_KEYWORDS.any { text.contains(it) } || BILL_NOTICE.containsMatchIn(text)
        }

        /**
         * 승인 문자에 붙는 혜택 예상 금액 ("할인예정 3,840원", "적립예정 120P").
         * 결제는 끝났으므로 "결제 예정" 안내로 보면 안 된다.
         */
        /**
         * 카드값 청구 안내 ("12/13결제금액(12/14기준) 338,000원"). 결제일 앞에 붙은 "결제금액"만 본다:
         * 승인 문자의 "결제금액 12,000원"은 지출이다.
         */
        internal val BILL_NOTICE = Regex("""\d{1,2}/\d{1,2}\s*결제금액""")

        private val BENEFIT_ESTIMATE = Regex("""(?:할인|적립)\s*예정""")

        /** MM/DD HH:mm, 초가 붙은 형식(07:08:52)도 초까지 시각으로 먹는다 (안 그러면 ":52"가 가맹점이 된다) */
        private val DATE_TIME = Regex("""(\d{1,2})[/.-](\d{1,2})\s*(\d{1,2}):(\d{2})(?::\d{2})?""")

        private val PAYMENT_KEYWORDS = listOf("승인", "결제", "사용", "출금", "입금", "취소", "이체")

        /** "스타벅스에서 5,500원" 의 가맹점. 줄 처음부터 "에서"까지 */
        private val AT_MERCHANT = Regex("""(?m)^\s*(?:\[[^\]]*\]\s*)?([^\n|]+?)에서\s*(?:\d{1,3}(?:,\d{3})+|\d+)\s*원""")

        /** 가맹점이 아닌 조각 (카드 이름, 안내 문구) */
        private val NOT_MERCHANT_WORDS = listOf("카드", "체크", "님", "알림", "완료", "Web발신", "토스", "잔액", "누적")

        /**
         * 결제처럼 보이지만 기록하면 안 되는 알림.
         * - 카드대금 출금: 카드 사용 시점에 이미 지출로 잡혔으므로 또 잡으면 이중 계산
         * - 승인거절·실패, 광고, 인증번호
         */
        private val IGNORE_KEYWORDS = listOf(
            "카드대금", "결제대금", "카드값", "거절", "실패", "(광고)", "[광고]", "인증번호", "예정",
            // 금융 앱의 홍보·혜택 푸시 ("결제하면 1,000원 캐시백")
            "캐시백", "이벤트", "혜택", "쿠폰", "받아가세요", "하면 ",
            // 상품권(아동수당·지역화폐 바우처 등)으로 낸 돈은 내 돈 지출이 아니다.
            // "상품권" 단독은 빼지 않는다: 카드로 상품권을 산 승인 문자(가맹점 "해피머니상품권")는 지출이다.
"상품권 사용", "상품권사용", "Point사용", "포인트사용", "포인트 사용",
            // 승인 문자 뒤에 따로 오는 누적 사용액 안내 ("총 사용액은 1,387,641원이며, 청구금액과는 상이합니다")
            "총 사용액", "총사용액",
            // 퇴직연금·펀드 운용 보고 ("납입금액"에 "입금"이 들어 있어 입금으로 읽힌다)
            "운용현황", "평가금액",
        )

        private const val MERCHANT_LOOKAHEAD_LINES = 3

        private val MERCHANT_LABEL = Regex("""(?:사용처|가맹점명?|이용처|이용가맹점)\s*[:：]?\s*\n?\s*([^\n]+)""")

        /** 한 줄 형식에서 가맹점 값 뒤에 이어지는 다음 항목 */
        private val NEXT_LABEL = Regex("""\s(?:거래시간|거래일시|이용일시|승인일시|누적|금액|승인금액|카드|손님명|고객명|거래종류|거래구분|승인번호|이용내역)""")
        private val NOT_MERCHANT_LINE = Regex("""^(?:승인|출금|입금|일시불|체크|결제|취소|이체|사용|원|[\d,\s()]|:)+$""")

        /** 이체 알림에서 내 계좌 쪽을 알아보는 낱말 */
        private val MY_ACCOUNT = listOf("통장", "계좌", "저금통", "세이프박스")

        private val MERCHANT_STOP_WORDS = listOf("누적", "잔액", "사용가능", "일시불", "할부")
    }
}
