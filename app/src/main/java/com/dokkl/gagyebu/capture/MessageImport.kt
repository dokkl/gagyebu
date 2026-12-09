package com.dokkl.gagyebu.capture

import java.time.LocalDateTime

/** 가져올 메시지 한 건. receivedAt 은 문자 저장소의 수신 시각 (붙여넣기는 알 수 없어 null) */
data class RawMessage(
    val body: String,
    val receivedAt: LocalDateTime? = null,
    /** 장문(LMS/MMS) 저장소에서 읽었는지. 카드사 문자는 대부분 장문이라 진단에 쓴다 */
    val isMms: Boolean = false,
    /** 삼성 메시지의 채팅+(RCS) 저장소에서 읽었는지. 요즘 카드사 승인 알림은 대부분 여기로 온다 */
    val isRcs: Boolean = false,
    /** 채팅+ 메시지의 가공 전 원본 (형식 확인용. 저장하지 않는다) */
    val original: String? = null,
)

/** 문자 저장소를 읽는 쪽. full 빌드에만 실제 구현이 있고, play 빌드는 isAvailable = false */
interface SmsSource {
    val isAvailable: Boolean

    /** 런타임에 요청할 권한 (없으면 null) */
    val permission: String?

    /** 마지막 [read] 에서 읽지 못한 저장소가 있으면 그 이유 (화면에 보여 준다) */
    val lastNote: String? get() = null

    /** [fromMillis] ~ [toMillis] 사이에 받은 문자 (SMS + 장문 MMS + 채팅+) */
    suspend fun read(fromMillis: Long, toMillis: Long): List<RawMessage>
}

/**
 * 붙여넣거나 공유받은 텍스트를 메시지 단위로 나눈다.
 * - 빈 줄은 메시지 경계
 * - "[Web발신]"으로 시작하는 줄은 새 메시지 시작
 * - "[신한카드]"처럼 금융기관 머리말로 시작하는 줄도 새 메시지 시작 (단, 바로 앞이 [Web발신] 뿐이면 같은 메시지)
 */
object MessageSplitter {
    fun split(text: String): List<String> {
        val messages = mutableListOf<List<String>>()
        var current = mutableListOf<String>()

        fun flush() {
            if (current.isNotEmpty()) messages += current
            current = mutableListOf()
        }

        for (raw in text.lines()) {
            val line = raw.trim()
            val hasContent = current.any { !it.startsWith("[Web발신]") }
            when {
                line.isEmpty() -> flush()
                line.startsWith("[Web발신]") -> { flush(); current += line }
                isInstitutionHeader(line) && hasContent -> { flush(); current += line }
                // RCS 카드 메시지는 "승인" 한 줄로 시작한다 (여러 건을 이어 붙여 복사한 경우)
                line in RCS_HEADERS && hasContent -> { flush(); current += line }
                else -> current += line
            }
        }
        flush()
        return messages.map { it.joinToString("\n") }
    }

    /** RCS 메시지 맨 위 제목 줄 (하나카드 "승인", 신한카드 "알림") */
    private val RCS_HEADERS = setOf("승인", "승인취소", "취소", "알림")

    private fun isInstitutionHeader(line: String): Boolean =
        line.startsWith("[") && line.contains("]") && Institutions.find(line.substringBefore("]")) != null
}

/** 메시지 목록에서 결제 알림만 골라 시간순으로 돌려준다 (승인 → 취소 순서가 지켜져야 취소가 원거래를 찾는다) */
object ImportAnalyzer {
    fun analyze(parser: PaymentParser, messages: List<RawMessage>, now: LocalDateTime): List<ParsedPayment> =
        analyzeWithMisses(parser, messages, now).payments

    data class Analysis(
        val payments: List<ParsedPayment>,
        /** 결제 문자처럼 보이는데 인식하지 못한 문자. 화면에만 보여 주고 저장하지 않는다 */
        val missed: List<RawMessage>,
    )

    fun analyzeWithMisses(parser: PaymentParser, messages: List<RawMessage>, now: LocalDateTime): Analysis {
        val payments = mutableListOf<ParsedPayment>()
        val missed = mutableListOf<RawMessage>()
        messages.forEach { m ->
            val parsed = parser.parse(SourceKind.SMS, null, null, m.body, m.receivedAt ?: now)
            when {
                parsed != null -> payments += parsed
                looksLikePayment(m.body) -> missed += m
            }
        }
        return Analysis(
            payments = payments.distinctBy { it.dedupKey() }.sortedBy { it.occurredAt },
            missed = missed.sortedByDescending { it.receivedAt },
        )
    }

    private val MONEY = Regex("""\d[\d,]*\s*원""")
    private val PAYMENT_HINTS = listOf("승인", "결제", "일시불", "할부", "체크", "출금", "사용")
    /**
     * 결제 승인이 아닌 안내 문자. 금액과 "사용"이 들어 있어도 기록할 결제가 아니다.
     * - 사용가능잔액 안내(복지카드 등), 통신사 멤버십 할인 내역, 요금제·로밍 안내
     * - 링크가 붙은 장문 안내 (카드 승인 문자에는 링크가 없다)
     */
    private val NOT_PAYMENT_HINTS = listOf(
        "광고", "인증번호", "결제예정", "청구", "명세서",
        "사용가능잔액", "멤버십", "할인혜택", "기본제공", "요금제", "http",
        "상품권 사용", "상품권사용", "Point사용", "포인트사용", "포인트 사용",
        "총 사용액", "총사용액", "운용현황", "평가금액",
    )

    /** 금액과 결제 낱말이 있으면 결제 문자일 가능성이 높다 (광고·명세서 안내는 제외) */
    internal fun looksLikePayment(body: String): Boolean =
        MONEY.containsMatchIn(body) && PAYMENT_HINTS.any { body.contains(it) } && NOT_PAYMENT_HINTS.none { body.contains(it) } &&
            !KoreanPaymentParser.BILL_NOTICE.containsMatchIn(body)
}
