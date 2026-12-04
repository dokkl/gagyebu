package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentMethodDetectorTest {
    private fun detect(institution: String, text: String, months: Int? = null) =
        PaymentMethodDetector.detect(institution, text, months)

    @Test
    fun `체크 표기가 있으면 체크카드`() {
        assertEquals(PaymentMethod.CHECK_CARD, detect("KB국민카드", "[KB국민체크] 승인 12,500원"))
        assertEquals(PaymentMethod.CHECK_CARD, detect("신한카드", "신한카드 체크승인 12,500원"))
        // 은행 문자라도 체크카드 출금이면 체크카드
        assertEquals(PaymentMethod.CHECK_CARD, detect("NH농협은행", "체크카드출금 12,500원 GS25"))
    }

    @Test
    fun `카드사 알림은 기본적으로 신용카드`() {
        assertEquals(PaymentMethod.CREDIT_CARD, detect("현대카드", "[현대카드] 승인 12,500원 일시불"))
        assertEquals(PaymentMethod.CREDIT_CARD, detect("삼성카드", "삼성카드 신용승인 12,500원"))
    }

    @Test
    fun `할부면 신용카드`() {
        assertEquals(PaymentMethod.CREDIT_CARD, detect("하나은행", "출금 300,000원", months = 3))
    }

    @Test
    fun `은행 입출금은 계좌`() {
        assertEquals(PaymentMethod.BANK, detect("신한은행", "출금 50,000원 월세"))
        assertEquals(PaymentMethod.BANK, detect("카카오뱅크", "입금 3,200,000원"))
        assertEquals(PaymentMethod.BANK, detect("토스뱅크", "입금 10,000원"))
    }

    @Test
    fun `페이 앱은 판별하지 않는다`() {
        assertNull(detect("카카오페이", "결제 12,500원"))
        assertNull(detect("네이버페이", "결제 12,500원"))
    }
}
