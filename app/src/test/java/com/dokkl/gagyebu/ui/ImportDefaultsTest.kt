package com.dokkl.gagyebu.ui

import com.dokkl.gagyebu.ui.importer.defaultFrom
import com.dokkl.gagyebu.ui.importer.monthRange
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ImportDefaultsTest {
    @Test
    fun `기본 시작일은 지난달 1일`() {
        assertEquals(LocalDate.of(2026, 11, 1), defaultFrom(LocalDate.of(2026, 12, 4)))
        assertEquals(LocalDate.of(2026, 12, 1), defaultFrom(LocalDate.of(2027, 1, 31)))
        assertEquals(LocalDate.of(2026, 2, 1), defaultFrom(LocalDate.of(2026, 3, 31)))
    }

    @Test
    fun `한 달 다시 가져오기 기간은 그 달 전체, 이번 달이면 오늘까지`() {
        val today = LocalDate.of(2026, 12, 9)
        assertEquals(LocalDate.of(2026, 11, 1) to LocalDate.of(2026, 11, 30), monthRange(YearMonth.of(2026, 11), today))
        assertEquals(LocalDate.of(2026, 12, 1) to today, monthRange(YearMonth.of(2026, 12), today))
    }
}
