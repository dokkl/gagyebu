package com.dokkl.gagyebu.domain

import com.dokkl.gagyebu.data.local.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryEmojiTest {

    @Test
    fun `이름 낱말로 이모지를 추천한다`() {
        assertEquals("👶", CategoryEmoji.suggest("아이 학원"))   // 육아가 교육(학원)보다 먼저
        assertEquals("☕", CategoryEmoji.suggest("커피"))
        assertEquals("🐶", CategoryEmoji.suggest("강아지 사료"))
        assertEquals("📈", CategoryEmoji.suggest("주식 배당"))
        assertEquals("✈️", CategoryEmoji.suggest(" 여행 "))
    }

    @Test
    fun `모르는 이름은 기본 이모지`() {
        assertEquals(CategoryEmoji.DEFAULT, CategoryEmoji.suggest("뭔가"))
        assertEquals(CategoryEmoji.DEFAULT, CategoryEmoji.suggest(""))
    }

    @Test
    fun `기본 카테고리 이모지는 고를 수 있는 목록에 있다`() {
        DefaultCategories.all.forEach { assertTrue(it.name, it.emoji in CategoryEmoji.CHOICES) }
        assertEquals(CategoryEmoji.CHOICES.size, CategoryEmoji.CHOICES.toSet().size)
    }
}
