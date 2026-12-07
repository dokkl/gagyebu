package com.dokkl.gagyebu.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 모델 답은 믿을 수 없으므로 검증 로직을 테스트한다. (실제 모델 호출은 기기에서만 가능) */
class AiPromptTest {
    private val categories = listOf("식비", "카페·간식", "교통", "쇼핑", "생활·마트")

    @Test
    fun `카테고리 - 목록에 있는 이름만 받아들인다`() {
        assertEquals("식비", AiCategoryPrompt.parse("식비", categories))
        assertEquals("교통", AiCategoryPrompt.parse(" \"교통\".\n", categories))
        assertEquals("쇼핑", AiCategoryPrompt.parse("→ 쇼핑", categories))
        assertNull(AiCategoryPrompt.parse("금융", categories)) // 지어낸 카테고리
        assertNull(AiCategoryPrompt.parse("모름", categories))
        assertNull(AiCategoryPrompt.parse("식비 또는 쇼핑", categories)) // 하나로 못 정함
        assertNull(AiCategoryPrompt.parse(null, categories))
        assertNull(AiCategoryPrompt.parse("", categories))
    }

    @Test
    fun `카테고리 - 프롬프트에 가맹점과 목록이 들어간다`() {
        val prompt = AiCategoryPrompt.build("(주)비바리퍼블리카", categories)
        assertTrue(prompt.contains("(주)비바리퍼블리카"))
        assertTrue(prompt.contains("1. 식비 (식당"))
        assertTrue(prompt.contains("0. 모름"))
        assertTrue(prompt.contains("가맹점: (주)우아한형제들\n답: 1"))
    }

    @Test
    fun `카테고리 - 번호나 이름 토막으로 답해도 받아들인다`() {
        assertEquals(categories[0], AiCategoryPrompt.parse("1", categories))
        assertEquals(categories[2], AiCategoryPrompt.parse("답: 3", categories))
        assertEquals(categories[1], AiCategoryPrompt.parse("2. 카페·간식", categories))
        assertEquals("카페·간식", AiCategoryPrompt.parse("카페", categories))
        assertNull(AiCategoryPrompt.parse("0", categories))
        assertNull(AiCategoryPrompt.parse("99", categories))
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
