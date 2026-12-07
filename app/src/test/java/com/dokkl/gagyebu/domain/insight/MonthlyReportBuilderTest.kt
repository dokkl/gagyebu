package com.dokkl.gagyebu.domain.insight

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class MonthlyReportBuilderTest {
    private val cafe = 2L to "카페"
    private val food = 1L to "식비"

    @Test
    fun `진행 중인 달은 지난달 같은 기간과 비교한다`() {
        val today = d("2026-12-10")
        val current = listOf(
            tx(d("2026-12-01"), 50_000, category = food),
            tx(d("2026-12-03"), 30_000, category = cafe, emoji = "☕"),
            tx(d("2026-12-08"), 20_000, category = cafe, emoji = "☕"),
        )
        val previous = listOf(
            tx(d("2026-11-02"), 60_000, category = food),
            tx(d("2026-11-05"), 10_000, category = cafe, emoji = "☕"),
            tx(d("2026-11-25"), 500_000, category = food), // 같은 기간(1~10일) 밖이라 비교에서 빠진다
        )
        val r = MonthlyReportBuilder.build(YearMonth.of(2026, 12), current, previous, today)!!
        assertEquals("이번 달 지금까지 100,000원 썼어요", r.headline)
        assertEquals("지난달 같은 기간보다 30,000원 더 썼어요.", r.lines[0])
        assertEquals("가장 많이 쓴 곳은 🍚 식비예요. 50,000원, 전체의 50%예요.", r.lines[1])
        assertEquals("☕ 카페 지출이 40,000원 늘었어요 (+400%).", r.lines[2])
        assertEquals("이 속도면 이번 달은 약 310,000원 쓰게 돼요.", r.lines[3])
        assertFalse(r.spentLess!!)
    }

    @Test
    fun `지난 달 리포트는 전체 달을 비교하고 덜 쓰면 칭찬한다`() {
        val today = d("2026-12-10")
        val current = listOf(tx(d("2026-11-03"), 100_000, category = 3L to "교통", emoji = "🚌"))
        val previous = listOf(tx(d("2026-10-20"), 150_000, category = 3L to "교통", emoji = "🚌"))
        val r = MonthlyReportBuilder.build(YearMonth.of(2026, 11), current, previous, today)!!
        assertEquals("11월에는 100,000원 썼어요", r.headline)
        assertEquals("10월보다 50,000원 덜 썼어요. 잘하고 있어요 👏", r.lines[0])
        assertEquals("가장 많이 쓴 곳은 🚌 교통이에요. 100,000원, 전체의 100%예요.", r.lines[1])
        assertTrue(r.lines.any { it == "돈을 안 쓴 날이 29일 있었어요 🌱" })
        assertTrue(r.spentLess!!)
    }

    @Test
    fun `지난달 기록이 없으면 비교 문장을 뺀다`() {
        val r = MonthlyReportBuilder.build(
            YearMonth.of(2026, 12), listOf(tx(d("2026-12-02"), 5_000)), emptyList(), d("2026-12-03"),
        )!!
        assertNull(r.spentLess)
        assertTrue(r.lines.first().startsWith("가장 많이 쓴 곳은"))
    }

    @Test
    fun `지출이 없으면 리포트도 없다`() {
        assertNull(MonthlyReportBuilder.build(YearMonth.of(2026, 12), emptyList(), emptyList(), d("2026-12-03")))
    }

    @Test
    fun `받침에 따라 이에요 예요`() {
        assertEquals("예요", MonthlyReportBuilder.copula("식비"))
        assertEquals("이에요", MonthlyReportBuilder.copula("교통"))
        assertEquals("예요", MonthlyReportBuilder.copula("OTT"))
    }
}
