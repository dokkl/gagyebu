package com.dokkl.gagyebu.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 모델 답은 믿을 수 없으므로 검증 로직을 테스트한다. (실제 모델 호출은 기기에서만 가능) */
class AiPromptTest {
    private val categories = listOf("식비", "카페·간식", "교통", "쇼핑", "생활·마트")

    @Test
    fun `카테고리 - 모델이 말한 업종을 카테고리로 옮긴다`() {
        assertEquals("카페·간식", AiCategoryPrompt.parse("커피 전문점", categories))
        assertEquals("생활·마트", AiCategoryPrompt.parse("업종: 편의점", categories))
        assertEquals("교통", AiCategoryPrompt.parse(" \"주유소\".\n설명", categories))
        assertEquals("쇼핑", AiCategoryPrompt.parse("온라인 쇼핑몰", categories))
        assertEquals("식비", AiCategoryPrompt.parse("음식 배달", categories))
        assertEquals("식비", AiCategoryPrompt.parse("식비", categories)) // 카테고리 이름 그대로
    }

    @Test
    fun `카테고리 - 모르는 업종이면 추천하지 않는다`() {
        assertNull(AiCategoryPrompt.parse("금융", categories))
        assertNull(AiCategoryPrompt.parse("모름", categories))
        assertNull(AiCategoryPrompt.parse("스마트폰 판매", categories)) // "마트"로 읽지 않는다
        assertNull(AiCategoryPrompt.parse("약국", categories)) // 목록에 의료·건강이 없다
        assertNull(AiCategoryPrompt.parse(null, categories))
        assertNull(AiCategoryPrompt.parse("", categories))
    }

    @Test
    fun `카테고리 - 프롬프트에 가맹점이 들어간다`() {
        val prompt = AiCategoryPrompt.build("(주)비바리퍼블리카", categories)
        assertTrue(prompt.endsWith("가게: (주)비바리퍼블리카\n업종:"))
    }

    private val text = "토스뱅크 체크카드\nGS25 역삼점 3,200원 썼어요. 잔액 1,250,000원"

    @Test
    fun `결제 - 알림에 있는 금액과 가맹점이면 받아들인다`() {
        val e = AiPaymentPrompt.parse(
            """{"payment":true,"amount":3200,"merchant":"GS25 역삼점","type":"expense","cancel":false}""", text,
        )!!
        assertEquals(3_200L, e.amount)
        assertEquals("GS25 역삼점", e.merchant)
        assertEquals(false, e.isIncome)
        assertEquals(false, e.isCancellation)
    }

    @Test
    fun `결제 - 군말이나 코드 블록이 붙어도 JSON 을 찾는다`() {
        val e = AiPaymentPrompt.parse("```json\n{\"payment\":true,\"amount\":\"3,200\",\"merchant\":\"GS25역삼점\",\"type\":\"expense\"}\n```", text)!!
        assertEquals(3_200L, e.amount)
        assertEquals("GS25역삼점", e.merchant) // 띄어쓰기만 다른 것은 인정
    }

    @Test
    fun `결제 - 알림에 없는 금액은 버린다`() {
        assertNull(AiPaymentPrompt.parse("""{"payment":true,"amount":32000,"merchant":"GS25 역삼점","type":"expense"}""", text))
    }

    @Test
    fun `결제 - 알림에 없는 가맹점은 비운다`() {
        val e = AiPaymentPrompt.parse("""{"payment":true,"amount":3200,"merchant":"세븐일레븐","type":"expense"}""", text)!!
        assertNull(e.merchant)
    }

    @Test
    fun `결제 - 결제가 아니라고 하거나 답이 엉망이면 null`() {
        assertNull(AiPaymentPrompt.parse("""{"payment":false}""", text))
        assertNull(AiPaymentPrompt.parse("결제 알림입니다.", text))
        assertNull(AiPaymentPrompt.parse(null, text))
        assertNull(AiPaymentPrompt.parse("""{"payment":true,"amount":0}""", text))
    }

    @Test
    fun `결제 - 입금과 취소`() {
        val income = AiPaymentPrompt.parse("""{"payment":true,"amount":50000,"merchant":null,"type":"income","cancel":false}""", "홍*동님이 50,000원을 보냈어요")!!
        assertEquals(true, income.isIncome)
        assertNull(income.merchant)
        val cancel = AiPaymentPrompt.parse("""{"payment":true,"amount":3200,"merchant":"GS25 역삼점","type":"expense","cancel":true}""", text)!!
        assertEquals(true, cancel.isCancellation)
    }
}
