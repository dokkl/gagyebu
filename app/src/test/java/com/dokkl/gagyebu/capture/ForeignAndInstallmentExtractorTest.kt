package com.dokkl.gagyebu.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ForeignAndInstallmentExtractorTest {

    private fun foreign(text: String) = ForeignAmountExtractor.extract(text)

    @Test
    fun `통화 코드가 앞에 오는 형식`() {
        assertEquals(ForeignAmount("USD", BigDecimal("12.99")), foreign("해외승인 USD 12.99 NETFLIX.COM"))
        assertEquals(ForeignAmount("EUR", BigDecimal("1234.50")), foreign("해외승인EUR1,234.50"))
    }

    @Test
    fun `숫자가 앞에 오는 형식과 한글 통화명`() {
        assertEquals(ForeignAmount("USD", BigDecimal("12.99")), foreign("12.99USD 승인"))
        assertEquals(ForeignAmount("JPY", BigDecimal("1500")), foreign("1,500엔 승인"))
        assertEquals(ForeignAmount("USD", BigDecimal("30")), foreign("30달러 결제"))
    }

    @Test
    fun `달러 기호`() {
        assertEquals(ForeignAmount("USD", BigDecimal("9.99")), foreign("승인 $9.99 STEAM"))
    }

    @Test
    fun `국내 결제와 주소는 외화가 아니다`() {
        assertNull(foreign("[신한카드] 승인 12,500원 12/04 12:31 스타벅스"))
        assertNull(foreign("배송지 101동 1203호"))
    }

    @Test
    fun `할부 개월 수`() {
        assertEquals(3, InstallmentExtractor.extract("360,000원 03개월 12/04"))
        assertEquals(3, InstallmentExtractor.extract("360,000원 할부(3)"))
        assertEquals(6, InstallmentExtractor.extract("무이자할부 6개월"))
        assertEquals(12, InstallmentExtractor.extract("할부12 승인"))
    }

    @Test
    fun `일시불과 1개월은 할부가 아니다`() {
        assertNull(InstallmentExtractor.extract("12,500원 일시불"))
        assertNull(InstallmentExtractor.extract("12,500원 01개월"))
        assertNull(InstallmentExtractor.extract("12,500원 승인"))
    }
}
