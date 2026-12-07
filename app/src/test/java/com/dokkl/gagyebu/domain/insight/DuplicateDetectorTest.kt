package com.dokkl.gagyebu.domain.insight

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateDetectorTest {
    private val day = d("2026-12-05")

    @Test
    fun `같은 곳 같은 금액이 30분 안에 두 번이면 의심`() {
        val a = tx(day, 32_000, "쿠팡", at = "12:00")
        val b = tx(day, 32_000, "(주)쿠팡", at = "12:20")
        val s = DuplicateDetector.detect(listOf(a, b)).single()
        assertEquals(a.id, s.first.id)
        assertEquals(b.id, s.second.id)
    }

    @Test
    fun `간격이 길거나 금액·가게가 다르면 아니다`() {
        val txs = listOf(
            tx(day, 4_500, "스타벅스", at = "09:00"),
            tx(day, 4_500, "스타벅스", at = "15:00"),
            tx(day, 4_500, "투썸", at = "09:05"),
            tx(day, 5_000, "스타벅스", at = "09:10"),
        )
        assertTrue(DuplicateDetector.detect(txs).isEmpty())
    }

    @Test
    fun `직접 입력을 실수로 두 번 저장한 경우`() {
        val base = 1_000_000L
        val txs = listOf(
            tx(day, 8_000, "김밥천국", createdAt = base),
            tx(day, 8_000, "김밥천국", createdAt = base + 60_000),
        )
        assertEquals(1, DuplicateDetector.detect(txs).size)
    }

    @Test
    fun `괜찮아요를 누른 쌍은 숨긴다`() {
        val a = tx(day, 32_000, "쿠팡", at = "12:00")
        val b = tx(day, 32_000, "쿠팡", at = "12:10")
        val key = DuplicateDetector.detect(listOf(a, b)).single().key
        assertTrue(DuplicateDetector.detect(listOf(b, a), dismissed = setOf(key)).isEmpty())
    }

    @Test
    fun `가게 이름이 없으면 판단하지 않는다`() {
        val txs = listOf(tx(day, 10_000, null, at = "12:00"), tx(day, 10_000, null, at = "12:01"))
        assertTrue(DuplicateDetector.detect(txs).isEmpty())
    }
}
