package com.dokkl.gagyebu.domain.insight

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringDetectorTest {
    private val today = d("2026-12-07")

    @Test
    fun `매달 비슷한 날 같은 금액이면 반복 지출`() {
        val txs = listOf(
            tx(d("2026-09-17"), 13_500, "넷플릭스"),
            tx(d("2026-10-17"), 13_500, "넷플릭스"),
            tx(d("2026-11-18"), 13_500, "넷플릭스"),
        )
        val r = RecurringDetector.detect(txs, today).single()
        assertEquals("넷플릭스", r.merchant)
        assertEquals(13_500L, r.amount)
        assertEquals(17, r.dayOfMonth)
        assertEquals(3, r.months)
        assertEquals(d("2026-12-17"), r.nextDate)
    }

    @Test
    fun `요금이 조금 오르거나 결제일이 주말로 밀려도 인정`() {
        val txs = listOf(
            tx(d("2026-08-30"), 55_000, "SKT 통신요금"),
            tx(d("2026-09-30"), 55_000, "SKT통신요금"), // 띄어쓰기 달라도 같은 곳
            tx(d("2026-10-31"), 55_000, "SKT 통신요금"),
            tx(d("2026-11-02"), 59_000, "SKT 통신요금"), // 말일이 주말이라 다음 달 2일로, 요금도 인상
        )
        // 30일과 2일은 월말·월초에 걸쳐 3일 차이로 본다
        val r = RecurringDetector.detect(txs, today).single()
        assertEquals(4, r.months)
        assertEquals(59_000L, r.amount)
    }

    @Test
    fun `한 달에 여러 번 가는 가게는 아니다`() {
        val txs = (9..11).flatMap { m ->
            listOf(tx(d("2026-%02d-03".format(m)), 4_500, "스타벅스"), tx(d("2026-%02d-20".format(m)), 4_500, "스타벅스"))
        }
        assertTrue(RecurringDetector.detect(txs, today).isEmpty())
    }

    @Test
    fun `두 달뿐이거나 중간에 빠지면 아니다`() {
        val two = listOf(tx(d("2026-10-05"), 9_900, "유튜브"), tx(d("2026-11-05"), 9_900, "유튜브"))
        assertTrue(RecurringDetector.detect(two, today).isEmpty())
        val gap = listOf(
            tx(d("2026-07-05"), 9_900, "유튜브"),
            tx(d("2026-08-05"), 9_900, "유튜브"),
            tx(d("2026-10-05"), 9_900, "유튜브"),
            tx(d("2026-11-05"), 9_900, "유튜브"),
        )
        assertTrue(RecurringDetector.detect(gap, today).isEmpty())
    }

    @Test
    fun `해지해서 최근에 안 나가면 뺀다`() {
        val txs = listOf(
            tx(d("2026-06-10"), 10_900, "멜론"),
            tx(d("2026-07-10"), 10_900, "멜론"),
            tx(d("2026-08-10"), 10_900, "멜론"),
        )
        assertTrue(RecurringDetector.detect(txs, today).isEmpty())
    }

    @Test
    fun `금액이 들쭉날쭉하거나 할부면 아니다`() {
        val vary = listOf(
            tx(d("2026-09-01"), 30_000, "이마트"),
            tx(d("2026-10-01"), 80_000, "이마트"),
            tx(d("2026-11-01"), 45_000, "이마트"),
        )
        assertTrue(RecurringDetector.detect(vary, today).isEmpty())
        val installment = (9..11).map { m -> tx(d("2026-%02d-15".format(m)), 100_000, "애플스토어", installment = true) }
        assertTrue(RecurringDetector.detect(installment, today).isEmpty())
    }
}
