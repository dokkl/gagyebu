package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class CardIdExtractorTest {
    @Test
    fun `카드 번호 표기를 찾는다`() {
        assertEquals("0123", CardIdExtractor.extract("신한복지(0123)승인 홍*동\n2,500원 12/04 14:37"))
        assertEquals("0*5*", CardIdExtractor.extract("승인\n금액\n45,000원\n카드\n하나0*5*\n손님명"))
        assertEquals("1337", CardIdExtractor.extract("삼성1337승인 홍*동\n6,500원 일시불"))
        assertEquals("1234", CardIdExtractor.extract("KB국민카드1234승인\n홍*동님\n38,000원"))
        assertEquals("1*2*", CardIdExtractor.extract("롯데1*2*체크승인 홍*동 4,800원"))
    }

    @Test
    fun `금액이나 별표뿐인 표기는 카드 번호가 아니다`() {
        assertNull(CardIdExtractor.extract("[신한카드] 승인 홍*동 12,500원 일시불 12/04 12:31 스타벅스"))
        assertNull(CardIdExtractor.extract("신한체크 10000원 승인"))
        assertNull(CardIdExtractor.extract("현대카드 **** 승인 5,000원"))
        assertNull(CardIdExtractor.extract("[KB국민은행] 출금 50,000원"))
    }

    @Test
    fun `파서가 카드 키를 채운다`() {
        val p = KoreanPaymentParser().parse(
            SourceKind.SMS, null, null,
            "알림\n신한복지(0123)승인 홍*동\n2,500원 12/04 14:37\n주식회사 굿플레이스\n잔액19,624원",
            LocalDateTime.of(2026, 12, 7, 20, 0),
        )!!
        assertEquals("신한카드 0123", p.cardKey)
    }

    @Test
    fun `등록한 카드는 정한 결제수단으로, 아니면 추정대로`() {
        val p = KoreanPaymentParser().parse(
            SourceKind.SMS, null, null,
            "신한복지(0123)승인 홍*동\n2,500원 12/04 14:37\n주식회사 굿플레이스",
            LocalDateTime.of(2026, 12, 7, 20, 0),
        )!!
        assertEquals(PaymentMethod.CREDIT_CARD, p.resolveMethod(emptyMap())) // 표시가 없어 신용으로 추정
        assertEquals(PaymentMethod.CHECK_CARD, p.resolveMethod(mapOf("신한카드 0123" to PaymentMethod.CHECK_CARD)))
        assertEquals(PaymentMethod.CREDIT_CARD, p.resolveMethod(mapOf("신한카드 9999" to PaymentMethod.CHECK_CARD)))
    }
}
