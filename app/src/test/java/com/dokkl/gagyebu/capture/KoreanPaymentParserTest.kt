package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * 테스트 문구는 국내 카드사·은행 알림의 흔한 형식을 본떠 직접 만든 예시다.
 * 실제 알림 샘플을 모으면 (이름·카드번호를 가려서) 여기에 케이스로 추가할 것.
 */
class KoreanPaymentParserTest {

    private val parser = KoreanPaymentParser()
    private val postedAt = LocalDateTime.of(2026, 12, 4, 12, 32)

    private fun sms(text: String) = parser.parse("com.samsung.android.messaging", "15447200", text, postedAt)

    @Test
    fun `한 줄 카드 승인 문자`() {
        val p = sms("[신한카드] 승인 홍*동 12,500원 일시불 12/04 12:31 스타벅스강남 누적 523,000원")!!
        assertEquals(TransactionType.EXPENSE, p.type)
        assertEquals(12_500L, p.amount)
        assertEquals("스타벅스강남", p.merchant)
        assertEquals("신한카드", p.institution)
        assertEquals(LocalDateTime.of(2026, 12, 4, 12, 31), p.occurredAt)
        assertFalse(p.isCancellation)
    }

    @Test
    fun `여러 줄 카드 승인 문자`() {
        val text = """
            [Web발신]
            KB국민카드1234승인
            홍*동님
            38,000원 일시불
            12/03 19:05
            배달의민족
            누적1,234,000원
        """.trimIndent()
        val p = sms(text)!!
        assertEquals(38_000L, p.amount)
        assertEquals("배달의민족", p.merchant)
        assertEquals("KB국민카드", p.institution)
        assertEquals(LocalDateTime.of(2026, 12, 3, 19, 5), p.occurredAt)
    }

    @Test
    fun `승인취소`() {
        val p = sms("[삼성카드] 승인취소 12,500원 12/04 13:10 스타벅스강남")!!
        assertTrue(p.isCancellation)
        assertEquals(TransactionType.EXPENSE, p.type)
        assertEquals(12_500L, p.amount)
    }

    @Test
    fun `은행 입금은 수입`() {
        val p = parser.parse(
            "com.kakaobank.channel", "입출금 알림",
            "입금 3,200,000원 12/01 09:00 (주)회사급여 잔액 4,000,000원", postedAt,
        )!!
        assertEquals(TransactionType.INCOME, p.type)
        assertEquals(3_200_000L, p.amount)
        assertEquals("(주)회사급여", p.merchant)
        assertEquals("카카오뱅크", p.institution)
    }

    @Test
    fun `이체 알림은 화살표 건너편 상대를 가맹점으로 본다`() {
        val income = parser.parse("com.kakaobank.channel", "입금 130,000원", "홍길동 → 입출금통장(1251)", postedAt)!!
        assertEquals(TransactionType.INCOME, income.type)
        assertEquals("홍길동", income.merchant)
        val out = parser.parse("com.kakaobank.channel", "출금 50,000원", "입출금통장(1251) → 김철수", postedAt)!!
        assertEquals(TransactionType.EXPENSE, out.type)
        assertEquals("김철수", out.merchant)
    }

    @Test
    fun `시각이 없으면 알림 수신 시각을 쓰고 가맹점은 비운다`() {
        val p = parser.parse("com.hyundaicard.appcard", "현대카드", "15,000원 결제되었습니다.", postedAt)!!
        assertEquals(postedAt, p.occurredAt)
        assertNull(p.merchant)
    }

    @Test
    fun `1월에 받은 12월 31일 알림은 작년으로 본다`() {
        val january = LocalDateTime.of(2027, 1, 1, 0, 5)
        val p = parser.parse("com.samsung.android.messaging", null, "[현대카드] 승인 5,000원 12/31 23:59 편의점", january)!!
        assertEquals(LocalDateTime.of(2026, 12, 31, 23, 59), p.occurredAt)
    }

    @Test
    fun `해외 결제는 외화만 기록하고 원화는 비운다`() {
        val p = sms("[신한카드] 해외승인 홍*동 USD 12.99 12/04 12:31 NETFLIX.COM")!!
        assertNull(p.amount)
        assertEquals("USD", p.foreign?.currency)
        assertEquals("12.99", p.foreign?.amount?.toPlainString())
        assertEquals("NETFLIX.COM", p.merchant)
    }

    @Test
    fun `해외 결제 알림에 원화가 있으면 원화를 쓴다`() {
        val p = sms("[KB국민카드] 해외승인 USD 12.99 (원화 17,532원) 12/04 12:31 AMAZON")!!
        assertEquals(17_532L, p.amount)
        assertEquals("USD", p.foreign?.currency)
    }

    @Test
    fun `할부 개월 수를 읽는다`() {
        val p = sms("[삼성카드] 승인 360,000원 03개월 12/04 12:31 하이마트")!!
        assertEquals(360_000L, p.amount)
        assertEquals(3, p.installmentMonths)
        assertEquals("하이마트", p.merchant)
    }

    @Test
    fun `일시불은 할부가 아니다`() {
        assertNull(sms("[신한카드] 승인 12,500원 일시불 12/04 12:31 스타벅스")!!.installmentMonths)
    }

    @Test
    fun `결제수단을 판별한다`() {
        assertEquals(PaymentMethod.CREDIT_CARD, sms("[신한카드] 승인 12,500원 일시불 12/04 12:31 스타벅스")!!.paymentMethod)
        assertEquals(PaymentMethod.CHECK_CARD, sms("[KB국민체크] 승인 12,500원 12/04 12:31 GS25")!!.paymentMethod)
        assertEquals(PaymentMethod.BANK, sms("[신한은행] 출금 50,000원 12/04 09:00 월세")!!.paymentMethod)
    }

    @Test
    fun `카드대금 출금은 이중 계산을 막기 위해 무시한다`() {
        assertNull(sms("[신한은행] 출금 523,000원 12/10 신한카드 카드대금 잔액 1,000,000원"))
    }

    @Test
    fun `광고와 승인거절은 무시한다`() {
        assertNull(sms("(광고)[신한카드] 12월 결제 시 최대 10,000원 할인!"))
        assertNull(sms("[삼성카드] 승인거절 12,500원 잔액부족"))
    }

    @Test
    fun `금융기관이 없는 일반 문자는 무시한다`() {
        assertNull(sms("엄마 오늘 저녁 30,000원 송금했어"))
    }

    @Test
    fun `카카오톡은 발신자가 금융기관 채널일 때만 처리한다`() {
        val text = "[신한카드] 승인 12,500원 12/04 12:31 스타벅스강남"
        assertNull(parser.parse("com.kakao.talk", "친구 이름", text, postedAt))
        val p = parser.parse("com.kakao.talk", "신한카드", text, postedAt)!!
        assertEquals(12_500L, p.amount)
    }

    @Test
    fun `롯데·우리·하나카드 앱 푸시는 앱 이름으로 기관을 정한다`() {
        val cases = mapOf(
            "com.lcacApp" to "롯데카드",
            "com.wooricard.smartapp" to "우리카드",
            "com.hanaskcard.paycla" to "하나카드",
        )
        cases.forEach { (pkg, expected) ->
            val p = parser.parse(pkg, "결제 알림", "9,900원 승인 12/04 12:31 넷플릭스", postedAt)!!
            assertEquals(expected, p.institution)
            assertEquals(9_900L, p.amount)
            assertEquals("넷플릭스", p.merchant)
        }
    }

    @Test
    fun `허용 목록에 없는 앱은 무시한다`() {
        assertNull(parser.parse("com.example.game", "신한카드", "[신한카드] 승인 12,500원", postedAt))
    }

    @Test
    fun `같은 문구는 같은 dedupKey`() {
        val a = sms("[신한카드] 승인 12,500원 12/04 12:31 스타벅스강남")!!
        val b = sms("[신한카드] 승인 12,500원 12/04 12:31 스타벅스강남 ")!!
        assertEquals(a.dedupKey(), b.dedupKey())
    }
}
