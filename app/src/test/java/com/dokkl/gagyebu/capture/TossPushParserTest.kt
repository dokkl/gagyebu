package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

/**
 * 토스뱅크 체크카드는 문자 없이 토스 앱 푸시만 온다.
 * 푸시는 시각이 없고, 금액이 제목에 있거나 가맹점이 제목에 있는 등 짧은 형식이라 따로 검사한다.
 * 실제 문구 샘플을 받으면 여기에 추가할 것.
 */
class TossPushParserTest {

    private val parser = KoreanPaymentParser()
    private val postedAt = LocalDateTime.of(2026, 12, 6, 12, 30)

    private fun toss(title: String?, text: String) = parser.parse("viva.republica.toss", title, text, postedAt)

    @Test
    fun `금액이 제목에 있는 푸시`() {
        val p = toss("5,500원 결제", "스타벅스 강남점 | 토스뱅크 체크카드")!!
        assertEquals(5_500L, p.amount)
        assertEquals("스타벅스 강남점", p.merchant)
        assertEquals("토스뱅크", p.institution)
        assertEquals(PaymentMethod.CHECK_CARD, p.paymentMethod)
        assertEquals(TransactionType.EXPENSE, p.type)
        assertEquals(postedAt, p.occurredAt)
    }

    @Test
    fun `가맹점이 제목에 있는 푸시`() {
        val p = toss("스타벅스 강남점", "토스뱅크 체크카드 5,500원 결제")!!
        assertEquals(5_500L, p.amount)
        assertEquals("스타벅스 강남점", p.merchant)
        assertEquals(PaymentMethod.CHECK_CARD, p.paymentMethod)
    }

    @Test
    fun `문장형 푸시`() {
        val p = toss("토스뱅크 체크카드", "GS25 역삼점에서 3,200원 결제했어요")!!
        assertEquals(3_200L, p.amount)
        assertEquals("GS25 역삼점", p.merchant)
        assertEquals(PaymentMethod.CHECK_CARD, p.paymentMethod)
    }

    @Test
    fun `여러 줄 푸시`() {
        val p = toss("결제 완료", "토스뱅크 체크카드\n쿠팡\n12,900원")!!
        assertEquals(12_900L, p.amount)
        assertEquals("쿠팡", p.merchant)
    }

    @Test
    fun `결제 취소 푸시`() {
        val p = toss("5,500원 결제 취소", "스타벅스 강남점 | 토스뱅크 체크카드")!!
        assertEquals(true, p.isCancellation)
        assertEquals(5_500L, p.amount)
    }

    @Test
    fun `홍보 푸시는 무시`() {
        assertNull(toss("토스뱅크 체크카드", "편의점에서 결제하면 1,000원 캐시백"))
        assertNull(toss("이번 달 혜택", "체크카드로 결제하고 최대 5,000원 받아가세요"))
    }

    @Test
    fun `제목이 본문에 이미 들어 있으면 두 번 붙이지 않는다`() {
        val p = toss("토스뱅크", "토스뱅크 체크카드 5,500원 결제 | 스타벅스")!!
        assertEquals(5_500L, p.amount)
        assertEquals("스타벅스", p.merchant)
    }

    @Test
    fun `모임통장 카드 푸시 - 가맹점 뒤에 잔액이 붙어 온다`() {
        val p = toss("55,500원 결제", "모임통장 카드 | 장보기좋은날 잔액 3,805,081원")!!
        assertEquals(55_500L, p.amount)
        assertEquals("장보기좋은날", p.merchant)
        assertEquals(TransactionType.EXPENSE, p.type)
    }
}
