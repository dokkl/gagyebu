package com.dokkl.gagyebu.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmountExtractorTest {

    @Test
    fun `승인 금액을 읽고 누적 금액은 무시한다`() {
        val text = "[신한카드] 승인 홍*동 12,500원 일시불 12/04 12:31 스타벅스강남 누적 523,000원"
        assertEquals(12_500L, AmountExtractor.extract(text))
    }

    @Test
    fun `누적 금액이 앞에 나와도 결제 금액을 읽는다`() {
        val text = "[KB국민] 누적523,000원 승인 12,500원 GS25"
        assertEquals(12_500L, AmountExtractor.extract(text))
    }

    @Test
    fun `잔액은 무시하고 출금액을 읽는다`() {
        val text = "잔액 1,000,000원 출금 30,000원"
        assertEquals(30_000L, AmountExtractor.extract(text))
    }

    @Test
    fun `쉼표 없는 금액도 읽는다`() {
        assertEquals(900L, AmountExtractor.extract("체크카드 출금 900원 편의점"))
    }

    @Test
    fun `금액이 없으면 null`() {
        assertNull(AmountExtractor.extract("오늘 저녁 뭐 먹을까"))
    }

    @Test
    fun `취소 문구를 감지한다`() {
        assertTrue(AmountExtractor.isCancellation("[삼성카드] 승인취소 12,500원"))
        assertFalse(AmountExtractor.isCancellation("[삼성카드] 승인 12,500원"))
    }
}
