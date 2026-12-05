package com.dokkl.gagyebu.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class MessageImportTest {

    @Test
    fun `빈 줄로 메시지를 나눈다`() {
        val text = "[신한카드] 승인 12,500원 12/04 12:31 스타벅스\n\n[현대카드] 승인 5,000원 12/04 13:00 GS25"
        assertEquals(2, MessageSplitter.split(text).size)
    }

    @Test
    fun `빈 줄 없이 붙어 있어도 Web발신과 카드사 머리말로 나눈다`() {
        val text = """
            [Web발신]
            [신한카드] 승인 12,500원
            12/04 12:31 스타벅스
            [Web발신]
            KB국민카드1234승인
            38,000원 일시불
            12/03 19:05 배달의민족
            [삼성카드] 승인 4,000원 12/04 18:00 CU
        """.trimIndent()
        val messages = MessageSplitter.split(text)
        assertEquals(3, messages.size)
        // [Web발신] 바로 다음 줄의 [신한카드] 는 같은 메시지
        assertTrue(messages[0].startsWith("[Web발신]\n[신한카드]"))
        assertTrue(messages[2].startsWith("[삼성카드]"))
    }

    @Test
    fun `여러 줄 한 메시지는 나누지 않는다`() {
        val text = "[신한카드] 승인 홍*동\n12,500원 일시불\n12/04 12:31\n스타벅스강남\n누적523,000원"
        assertEquals(1, MessageSplitter.split(text).size)
    }

    @Test
    fun `결제 문자만 골라 시간순으로 정렬하고 같은 문구는 하나로`() {
        val now = LocalDateTime.of(2026, 12, 4, 20, 0)
        val messages = listOf(
            RawMessage("[삼성카드] 승인취소 12,500원 12/04 13:10 스타벅스"),
            RawMessage("엄마 저녁 먹고 와?"),
            RawMessage("[삼성카드] 승인 12,500원 12/04 12:31 스타벅스"),
            RawMessage("[삼성카드] 승인 12,500원 12/04 12:31 스타벅스"),
            RawMessage("(광고)[삼성카드] 최대 10,000원 할인"),
        )
        val result = ImportAnalyzer.analyze(KoreanPaymentParser(), messages, now)
        assertEquals(2, result.size)
        // 승인이 취소보다 먼저 와야 취소가 원거래를 찾는다
        assertEquals(false, result[0].isCancellation)
        assertEquals(true, result[1].isCancellation)
    }

    @Test
    fun `문자 수신 시각으로 연도를 정한다`() {
        // 12/31 에 받은 문자를 1월에 가져와도 작년으로 들어가야 한다
        val received = LocalDateTime.of(2026, 12, 31, 23, 59)
        val result = ImportAnalyzer.analyze(
            KoreanPaymentParser(),
            listOf(RawMessage("[현대카드] 승인 5,000원 12/31 23:58 편의점", received)),
            now = LocalDateTime.of(2027, 1, 15, 9, 0),
        )
        assertEquals(LocalDateTime.of(2026, 12, 31, 23, 58), result.single().occurredAt)
    }
}
