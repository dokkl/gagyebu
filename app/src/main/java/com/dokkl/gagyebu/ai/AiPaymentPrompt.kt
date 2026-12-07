package com.dokkl.gagyebu.ai

/**
 * 규칙 파서가 못 읽은 결제 알림에서 금액·가맹점을 뽑는다.
 *
 * 모델은 숫자를 지어낼 수 있으므로 답을 그대로 믿지 않는다:
 * - 금액은 알림 글자에 실제로 있는 숫자여야 한다
 * - 가맹점은 알림 글자에 실제로 있는 문자열이어야 한다
 * 둘 중 하나라도 어긋나면 그 값은 버린다. 날짜·시각은 모델에 맡기지 않고 알림 수신 시각을 쓴다.
 */
object AiPaymentPrompt {

    data class Extracted(val amount: Long, val merchant: String?, val isIncome: Boolean, val isCancellation: Boolean)

    fun build(text: String): String = """
        |아래는 한국 카드사·은행 앱의 알림입니다. 실제 결제·출금·입금 알림이면 내용을 JSON 한 줄로 뽑으세요.
        |- amount: 이번에 결제(또는 입출금)된 원화 금액. 숫자만. 잔액·누적·한도 금액은 아닙니다.
        |- merchant: 돈을 쓴 가게 이름. 알림에 적힌 글자 그대로. 없으면 null
        |- type: "expense"(지출) 또는 "income"(입금)
        |- cancel: 승인취소·환불이면 true
        |- 광고, 혜택 안내, 잔액 안내, 결제 예정 안내처럼 실제 거래가 아니면 {"payment":false} 만 답하세요.
        |- JSON 말고 다른 글은 쓰지 마세요.
        |
        |예시
        |알림: 스타벅스 강남점에서 5,500원 결제했어요
        |{"payment":true,"amount":5500,"merchant":"스타벅스 강남점","type":"expense","cancel":false}
        |알림: 이번 주 편의점에서 결제하면 1,000원 캐시백
        |{"payment":false}
        |
        |알림: ${text.trim().take(MAX_TEXT)}
    """.trimMargin()

    fun parse(answer: String?, originalText: String): Extracted? {
        val json = answer?.let { JSON_OBJECT.find(it)?.value } ?: return null
        if (PAYMENT_FALSE.containsMatchIn(json)) return null
        val amount = AMOUNT.find(json)?.groupValues?.get(1)?.replace(",", "")?.toLongOrNull()?.takeIf { it > 0 } ?: return null
        if (amount !in numbersIn(originalText)) return null

        val merchant = MERCHANT.find(json)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.isNotEmpty() && it != "null" && squash(originalText).contains(squash(it)) }
            ?.take(30)
        return Extracted(
            amount = amount,
            merchant = merchant,
            isIncome = TYPE_INCOME.containsMatchIn(json),
            isCancellation = CANCEL_TRUE.containsMatchIn(json),
        )
    }

    /** 알림에 실제로 적힌 숫자들 ("12,500" → 12500) */
    private fun numbersIn(text: String): Set<Long> =
        NUMBER.findAll(text).mapNotNull { it.value.replace(",", "").toLongOrNull() }.toSet()

    private fun squash(s: String): String = s.replace(Regex("""\s+"""), "")

    private const val MAX_TEXT = 500
    private val JSON_OBJECT = Regex("""\{[^{}]*\}""")
    private val PAYMENT_FALSE = Regex(""""payment"\s*:\s*false""")
    private val AMOUNT = Regex(""""amount"\s*:\s*"?([\d,]+)""")
    private val MERCHANT = Regex(""""merchant"\s*:\s*"([^"]*)"""")
    private val TYPE_INCOME = Regex(""""type"\s*:\s*"income"""")
    private val CANCEL_TRUE = Regex(""""cancel"\s*:\s*true""")
    private val NUMBER = Regex("""\d{1,3}(?:,\d{3})+|\d+""")
}
