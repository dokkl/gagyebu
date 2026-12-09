package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * 카드사 문자는 "카드"를 빼고 줄여 쓰는 경우가 많다 ("삼성1337승인", "우리(1234)승인").
 * 예시 문구는 흔한 형식을 본떠 만든 것이다. 실제 샘플을 받으면 추가할 것.
 */
class CardSmsFormatsTest {
    private val parser = KoreanPaymentParser()
    private val now = LocalDateTime.of(2026, 12, 7, 20, 0)

    private fun sms(text: String) = parser.parse(SourceKind.SMS, null, null, text, now)

    @Test
    fun `삼성카드 줄임 표기`() {
        val p = sms("[Web발신]\n삼성1337승인 홍*동\n6,500원 일시불\n12/04 12:31 스타벅스\n누적123,456원")!!
        assertEquals("삼성카드", p.institution)
        assertEquals(6_500L, p.amount)
        assertEquals("스타벅스", p.merchant)
        assertEquals(PaymentMethod.CREDIT_CARD, p.paymentMethod)
    }

    @Test
    fun `우리카드 괄호 표기`() {
        val p = sms("[Web발신]\n우리(1234)승인\n홍*동님\n12,500원 일시불\n12/05 08:10\nGS25역삼\n누적300,000원")!!
        assertEquals("우리카드", p.institution)
        assertEquals("GS25역삼", p.merchant)
    }

    @Test
    fun `하나카드 줄임 표기`() {
        val p = sms("[Web발신]\n하나(1*2*)홍*동님 32,000원 일시불 승인 12/05 19:20 배달의민족")!!
        assertEquals("하나카드", p.institution)
        assertEquals(32_000L, p.amount)
    }

    @Test
    fun `롯데 체크 줄임 표기`() {
        val p = sms("[Web발신]\n롯데1*2*체크승인 홍*동 4,800원 12/06 07:55 이디야")!!
        assertEquals("롯데카드", p.institution)
        assertEquals(PaymentMethod.CHECK_CARD, p.paymentMethod)
    }

    @Test
    fun `은행 머리말은 카드로 잘못 보지 않는다`() {
        assertEquals(null, Institutions.find("[KB]12/04 12:31\n123***45\n홍길동\n출금\n50,000\n잔액1,000,000"))
    }

    @Test
    fun `못 읽은 결제 문자 후보`() {
        assertTrue(ImportAnalyzer.looksLikePayment("XX카드 1*2* 승인 12,000원"))
        assertFalse(ImportAnalyzer.looksLikePayment("(광고) 결제하면 5,000원 할인"))
        assertFalse(ImportAnalyzer.looksLikePayment("12월 카드 청구금액 500,000원 결제예정"))
        assertFalse(ImportAnalyzer.looksLikePayment("오늘 저녁 뭐 먹을래?"))
    }

    @Test
    fun `초가 붙은 시각은 가맹점으로 읽지 않는다`() {
        val p = sms("[신한은행] 11/20 07:08:52\n출금 3,250,000원\n홍길동")!!
        assertEquals(LocalDateTime.of(2026, 11, 20, 7, 8), p.occurredAt)
        assertEquals("홍길동", p.merchant) // 금액 줄은 건너뛴다 (받는 사람 이름이 적힌 은행 문자)
    }

    @Test
    fun `결제가 아닌 안내 문자는 못 읽은 결제로 보여주지 않는다`() {
        // 실제로 받은 안내 문자 형식 (이름은 가림)
        val notices = listOf(
            "[Web발신]\n신한법인복지카드 홍*동 님의 금월 사용가능잔액 24,624원 입니다.",
            "[Web발신]\n○ T 멤버십 이용내역 안내\n  ● MGC 성남제일초교점\n  ● 1,700원 이용 (11/21 13:39)\n  ● 할인혜택 340원",
            "[Web발신]\n[SKT] 베이직플러스의 기본제공 영상/부가통화를 처음 사용하셨습니다. 요금(음성 1.98원/초) 부과",
            "[Web발신]\n[SKT] <baro 16GB>(59,000원)에 대해 안내드립니다. 문자 무료 사용 https://m.tworld.co.kr",
            // 카드값 청구 안내: 결제일 금액은 쓸 때 이미 지출로 잡혔다 (이중 계산)
            "[신한카드] \n홍*동님\n12/13결제금액(12/14기준)\n338,000원(결제:토스뱅크)",
            "[신한카드] \n홍*동님\n11/13결제금액(11/13기준)\n1,009,450원(연회비 5,000원 포함)\n(결제:토스뱅크)",
            // 승인 문자 바로 뒤에 오는 누적 사용액 안내 (채팅+)
            "[하나카드] 승인 안내\n\n◆ 홍*동님 하나카드 총 사용액은\n   1,387,641원이며, 청구금액과는 상이합니다.\n",
            // 퇴직연금 운용현황: "납입금액"의 "입금", 펀드 이름의 "KB" 때문에 입금으로 읽혔었다
            "[Web발신]\n[한화투자]\n홍*동 고객님, 퇴직연금(확정기여형) 운용현황을 안내 드립니다.\n ＊ 기준일 : 2026/10/30\n" +
                " ＊ 납입금액   : 60,964,200원\n ＊ 평가금액   : 66,631,048원\n ＊ 단순수익율 : 9.30%\n\n" +
                "▶적립금현황(평가금액/수익률/투자비중)\n - KB스타미국나스닥100인덱스증권자투자신탁(주식-파생형)(H)C-퇴직e(수익증권) 22,815,689원(14.08%)(34.24%)\n" +
                " - 현금성자산(현금성자산) 237,893원(0.00%)(0.36%)",
        )
        notices.forEach { body ->
            assertFalse(body, ImportAnalyzer.looksLikePayment(body))
            assertEquals(body, null, sms(body))
        }
    }

    /** 하나카드 RCS 카드 메시지를 복사하거나 알림으로 받은 형식 (이름은 가림) */
    private val hanaRcsLines = "승인\n금액\n45,000원\n카드\n하나0*5*\n손님명\n홍*동\n거래종류\n신용\n거래구분\n일시불\n" +
        "사용처\n한국공항공사김포\n거래시간\n12/02 23:02\n누적금액\n2,620,501원\n이용내역확인"

    @Test
    fun `하나카드 RCS 메시지 - 항목마다 줄바꿈`() {
        val p = sms(hanaRcsLines)!!
        assertEquals("하나카드", p.institution)
        assertEquals(45_000L, p.amount)
        assertEquals("한국공항공사김포", p.merchant)
        assertEquals(LocalDateTime.of(2026, 12, 2, 23, 2), p.occurredAt)
        assertEquals(PaymentMethod.CREDIT_CARD, p.paymentMethod)
    }

    @Test
    fun `하나카드 RCS 메시지 - 항목과 값이 한 줄`() {
        val text = "[Web발신]\n승인\n금액 45,000원\n카드 하나0*5*\n손님명 홍*동\n거래종류 체크\n거래구분 일시불\n" +
            "사용처 한국공항공사김포\n거래시간 12/02 23:02\n누적금액 2,620,501원"
        val p = sms(text)!!
        assertEquals("하나카드", p.institution)
        assertEquals("한국공항공사김포", p.merchant)
        assertEquals(PaymentMethod.CHECK_CARD, p.paymentMethod)
    }

    @Test
    fun `하나카드 RCS 메시지 - 알림처럼 한 줄로 이어진 경우`() {
        val text = "승인 금액 3,500원 카드 하나0*5* 손님명 홍*동 거래종류 신용 거래구분 일시불 사용처 메가커피 판교점 거래시간 12/04 08:41 누적금액 2,624,001원"
        val p = sms(text)!!
        assertEquals(3_500L, p.amount)
        assertEquals("메가커피 판교점", p.merchant)
        assertEquals("하나카드", p.institution)
    }

    /** 실제로 받은 하나카드 주유 결제 (이름은 가림). "할인예정"이 결제 예정 안내로 잘못 걸러졌었다 */
    @Test
    fun `하나카드 RCS 메시지 - 할인예정 금액이 있어도 결제다`() {
        val lines = "금액 60,000원\n할인예정 3,840원\n카드 하나05\n손님명 홍*동\n거래종류 신용\n거래구분 일시불\n" +
            "사용처 아시아에너지(유)\n거래시간 12/08 07:08"
        val texts = listOf(lines, "승인\n$lines", lines.replace('\n', ' '))
        texts.forEach { text ->
            val p = sms(text)
            assertTrue(text, p != null)
            assertEquals(text, 60_000L, p!!.amount)
            assertEquals(text, "하나카드", p.institution)
            assertEquals(text, "아시아에너지(유)", p.merchant)
            assertEquals(text, LocalDateTime.of(2026, 12, 8, 7, 8), p.occurredAt)
            assertTrue(text, ImportAnalyzer.looksLikePayment(text))
        }
    }

    @Test
    fun `RCS 카드 메시지 여러 건을 이어 붙여도 나눈다`() {
        val pasted = hanaRcsLines + "\n" + hanaRcsLines.replace("45,000원", "3,500원").replace("12/02 23:02", "12/04 08:41")
        val messages = MessageSplitter.split(pasted)
        assertEquals(2, messages.size)
        val payments = ImportAnalyzer.analyze(parser, messages.map { RawMessage(it) }, now)
        assertEquals(listOf(45_000L, 3_500L), payments.map { it.amount })
    }

    @Test
    fun `신한 복지카드 RCS 메시지`() {
        val text = "알림\n신한복지(0123)승인 홍*동\n2,500원 12/04 14:37\n주식회사 굿플레이스\n잔액19,624원"
        val p = sms(text)!!
        assertEquals("신한카드", p.institution)
        assertEquals(2_500L, p.amount)
        assertEquals("주식회사 굿플레이스", p.merchant)
        assertEquals(LocalDateTime.of(2026, 12, 4, 14, 37), p.occurredAt)
    }

    @Test
    fun `신한 복지카드 한 줄 메시지 - 머리말 뒤에 카드 이름`() {
        // 제목(발신자 이름) 없이 원문만 있을 때도 카드사를 알아야 한다 (붙여넣기, AI 재해석)
        val p = sms("[Web발신] 신한복지(0123)승인 홍*동 1,500원 12/09 09:13 주식회사 굿플레이스 잔액15,624원")!!
        assertEquals("신한카드", p.institution)
        assertEquals(1_500L, p.amount)
        assertEquals("주식회사 굿플레이스", p.merchant)
    }

    @Test
    fun `신한 RCS 메시지 여러 건 붙여넣기`() {
        val one = "알림\n신한복지(0123)승인 홍*동\n2,500원 12/04 14:37\n주식회사 굿플레이스\n잔액19,624원"
        val two = "알림\n신한복지(0123)승인 홍*동\n4,500원 12/04 08:10\n메가커피\n잔액22,124원"
        val messages = MessageSplitter.split("$one\n$two")
        assertEquals(2, messages.size)
    }

    @Test
    fun `상품권 사용은 지출이 아니다`() {
        val voucher = "알림\n[신한카드] 성남시 아동수당상품권 사용안내 사용 104,000원 잔여 160,000원"
        assertEquals(null, sms(voucher))
        assertFalse(ImportAnalyzer.looksLikePayment(voucher))
    }

    @Test
    fun `카드로 상품권을 산 것은 지출이다`() {
        val p = sms("[신한카드] 승인 홍*동 50,000원 일시불 12/04 12:31 해피머니상품권")!!
        assertEquals(50_000L, p.amount)
        assertEquals("해피머니상품권", p.merchant)
    }
}
