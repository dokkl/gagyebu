package com.dokkl.gagyebu.ui

import com.dokkl.gagyebu.ui.importer.defaultFrom
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ImportDefaultsTest {
    @Test
    fun `기본 시작일은 지난달 1일`() {
        assertEquals(LocalDate.of(2026, 11, 1), defaultFrom(LocalDate.of(2026, 12, 4)))
        assertEquals(LocalDate.of(2026, 12, 1), defaultFrom(LocalDate.of(2027, 1, 31)))
        assertEquals(LocalDate.of(2026, 2, 1), defaultFrom(LocalDate.of(2026, 3, 31)))
    }
}
