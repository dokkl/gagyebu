package com.dokkl.gagyebu.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryRulesTest {

    @Test
    fun `이름 검증`() {
        assertNull(CategoryRules.validateName("반려동물", listOf("식비", "교통")))
        assertEquals("이름을 입력해 주세요", CategoryRules.validateName("   ", emptyList()))
        assertEquals("같은 이름의 카테고리가 이미 있어요", CategoryRules.validateName(" 식비 ", listOf("식비")))
        assertEquals(
            "이름은 12자 이하로 입력해 주세요",
            CategoryRules.validateName("가".repeat(13), emptyList()),
        )
        assertNull(CategoryRules.validateName("가".repeat(12), emptyList()))
    }

    @Test
    fun `순서 이동`() {
        val ids = listOf(1L, 2L, 3L, 4L)
        assertEquals(listOf(2L, 1L, 3L, 4L), CategoryRules.move(ids, 1, 0))
        assertEquals(listOf(1L, 3L, 2L, 4L), CategoryRules.move(ids, 1, 2))
        assertEquals(listOf(2L, 3L, 4L, 1L), CategoryRules.move(ids, 0, 3))
    }

    @Test
    fun `범위를 벗어난 이동은 그대로`() {
        val ids = listOf(1L, 2L, 3L)
        assertEquals(ids, CategoryRules.move(ids, 0, -1))
        assertEquals(ids, CategoryRules.move(ids, 2, 3))
        assertEquals(ids, CategoryRules.move(ids, 1, 1))
    }

    @Test
    fun `새 카테고리 색은 안 쓴 색부터`() {
        val used = CategoryRules.PALETTE.take(3)
        assertEquals(CategoryRules.PALETTE[3], CategoryRules.suggestColor(used))
        assertEquals(CategoryRules.PALETTE[0], CategoryRules.suggestColor(CategoryRules.PALETTE))
    }

    @Test
    fun `예전 색은 모두 파스텔 선택지로 옮겨진다`() {
        assertEquals(16, CategoryRules.PALETTE.toSet().size)
        CategoryRules.LEGACY_TO_PASTEL.forEach { (legacy, pastel) ->
            assertTrue("$legacy", pastel in CategoryRules.PALETTE)
            assertFalse("$legacy", legacy in CategoryRules.PALETTE)
        }
        com.dokkl.gagyebu.data.local.DefaultCategories.all.forEach { assertTrue(it.name, it.color in CategoryRules.PALETTE) }
    }
}
