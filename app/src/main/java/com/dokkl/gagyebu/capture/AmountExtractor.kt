package com.dokkl.gagyebu.capture

/**
 * 알림 문구에서 결제 금액을 뽑는다.
 *
 * 가장 흔한 버그는 "누적 523,000원", "잔액 1,000,000원" 같은 금액을 결제 금액으로 읽는 것이다.
 * 금액 바로 앞에 제외 키워드가 있으면 건너뛴다.
 */
object AmountExtractor {
    private val AMOUNT = Regex("""(\d{1,3}(?:,\d{3})+|\d+)\s*원""")
    private val EXCLUDE_KEYWORDS = listOf("누적", "잔액", "한도", "사용가능", "포인트")
    private const val LOOK_BEHIND = 8

    fun extract(text: String): Long? =
        AMOUNT.findAll(text)
            .firstOrNull { match ->
                val prefix = text.substring(maxOf(0, match.range.first - LOOK_BEHIND), match.range.first)
                EXCLUDE_KEYWORDS.none { prefix.contains(it) }
            }
            ?.groupValues?.get(1)
            ?.replace(",", "")
            ?.toLongOrNull()

    fun isCancellation(text: String): Boolean = text.contains("취소")
}
