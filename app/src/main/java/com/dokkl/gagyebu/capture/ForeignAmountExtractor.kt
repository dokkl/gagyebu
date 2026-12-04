package com.dokkl.gagyebu.capture

import java.math.BigDecimal

data class ForeignAmount(val currency: String, val amount: BigDecimal)

/**
 * 해외 결제 알림에서 외화 금액을 뽑는다. "USD 12.99", "12.99USD", "$9.99", "1,500엔" 등.
 * 승인 시점에는 원화 청구액이 확정되지 않는 경우가 많아, 원화는 사용자가 나중에 입력한다.
 */
object ForeignAmountExtractor {
    private val CODES = listOf(
        "USD", "EUR", "JPY", "CNY", "GBP", "HKD", "SGD", "AUD", "CAD", "CHF", "NZD", "THB", "VND", "PHP", "TWD",
    )

    /** "동"(베트남 동)은 주소(101동)와 헷갈리므로 넣지 않는다 */
    private val WORDS = mapOf("달러" to "USD", "엔" to "JPY", "유로" to "EUR", "위안" to "CNY", "파운드" to "GBP")

    private const val NUM = """(\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)"""
    private val codeAlternation = CODES.joinToString("|")
    private val CODE_FIRST = Regex("""(?<![A-Za-z])($codeAlternation)\s*$NUM""")
    private val NUM_FIRST = Regex("""$NUM\s*($codeAlternation|${WORDS.keys.joinToString("|")})(?![A-Za-z])""")
    private val DOLLAR = Regex("""(?:US)?\$\s*$NUM""")

    fun extract(text: String): ForeignAmount? {
        CODE_FIRST.find(text)?.let { m ->
            return ForeignAmount(m.groupValues[1], m.groupValues[2].toAmount())
        }
        NUM_FIRST.find(text)?.let { m ->
            val unit = m.groupValues[2]
            return ForeignAmount(WORDS[unit] ?: unit, m.groupValues[1].toAmount())
        }
        DOLLAR.find(text)?.let { m ->
            return ForeignAmount("USD", m.groupValues[1].toAmount())
        }
        return null
    }

    private fun String.toAmount() = BigDecimal(replace(",", ""))
}

/** "03개월", "할부(3)", "무이자할부 6개월" → 개월 수. 일시불이거나 못 찾으면 null. */
object InstallmentExtractor {
    private val PATTERNS = listOf(
        Regex("""할부\s*\(?\s*(\d{1,2})"""),
        Regex("""(\d{1,2})\s*개월"""),
    )

    fun extract(text: String): Int? {
        if (text.contains("일시불")) return null
        return PATTERNS.firstNotNullOfOrNull { regex ->
            regex.find(text)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 2..36 }
        }
    }
}
