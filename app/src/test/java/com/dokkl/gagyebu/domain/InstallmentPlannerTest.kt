package com.dokkl.gagyebu.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class InstallmentPlannerTest {

    @Test
    fun `나머지는 첫 달에 더하고 합계는 원금과 같다`() {
        val parts = InstallmentPlanner.split(100_000, 3, LocalDate.of(2026, 12, 4))
        assertEquals(listOf(33_334L, 33_333L, 33_333L), parts.map { it.amount })
        assertEquals(100_000L, parts.sumOf { it.amount })
        assertEquals(listOf(1, 2, 3), parts.map { it.index })
    }

    @Test
    fun `매월 같은 날, 없는 날은 말일로`() {
        val parts = InstallmentPlanner.split(300_000, 3, LocalDate.of(2026, 1, 31))
        assertEquals(
            listOf(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)),
            parts.map { it.date },
        )
    }

    @Test
    fun `해를 넘기는 할부`() {
        val parts = InstallmentPlanner.split(120_000, 2, LocalDate.of(2026, 12, 15))
        assertEquals(LocalDate.of(2027, 1, 15), parts.last().date)
    }
}
