package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.TransactionType.EXPENSE
import com.dokkl.gagyebu.domain.TransactionType.INCOME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryGuesserTest {
    @Test
    fun `가맹점 키워드로 카테고리를 추측한다`() {
        assertEquals("카페·간식", CategoryGuesser.guess("스타벅스강남", EXPENSE))
        assertEquals("교통", CategoryGuesser.guess("카카오T 택시", EXPENSE))
        assertEquals("생활·마트", CategoryGuesser.guess("GS25 역삼점", EXPENSE))
    }

    @Test
    fun `구체적인 규칙이 먼저 적용된다`() {
        assertEquals("식비", CategoryGuesser.guess("쿠팡이츠", EXPENSE))
        assertEquals("쇼핑", CategoryGuesser.guess("쿠팡", EXPENSE))
        assertEquals("교통", CategoryGuesser.guess("KTX 서울역", EXPENSE))
    }

    @Test
    fun `키즈카페는 카페가 아니라 육아`() {
        assertEquals("육아", CategoryGuesser.guess("점핑키즈카페 송파점", EXPENSE))
        assertEquals("육아", CategoryGuesser.guess("토이저러스 잠실", EXPENSE))
        assertEquals("카페·간식", CategoryGuesser.guess("스타벅스", EXPENSE))
        assertEquals("의료·건강", CategoryGuesser.guess("튼튼소아과의원", EXPENSE))
    }

    @Test
    fun `모르는 가맹점은 null, 기본값은 기타`() {
        assertNull(CategoryGuesser.guess("알수없는상점", EXPENSE))
        assertNull(CategoryGuesser.guess(null, EXPENSE))
        assertEquals("기타 지출", CategoryGuesser.fallback(EXPENSE))
        assertEquals("기타 수입", CategoryGuesser.fallback(INCOME))
    }

    @Test
    fun `수입은 급여 키워드만 본다`() {
        assertEquals("급여", CategoryGuesser.guess("(주)회사급여", INCOME))
    }
}
