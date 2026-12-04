package com.dokkl.gagyebu.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class FormattersTest {
    @Test
    fun `원화는 천 단위 쉼표로 표시한다`() {
        assertEquals("1,234,500원", formatWon(1_234_500))
        assertEquals("0원", formatWon(0))
    }

    @Test
    fun `연월 표시`() {
        assertEquals("2026년 12월", formatYearMonth(YearMonth.of(2026, 12)))
    }
}
