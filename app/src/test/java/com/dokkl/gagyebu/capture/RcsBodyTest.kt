package com.dokkl.gagyebu.capture

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

/** 채팅+ 리치 카드의 실제 JSON 구조는 확인하지 못했다. 표준 리치 카드 모양을 본뜬 예시다. */
class RcsBodyTest {
    private val parser = KoreanPaymentParser()
    private val now = LocalDateTime.of(2026, 12, 7, 20, 0)

    @Test
    fun `일반 글자는 그대로`() {
        val text = "신한복지(0123)승인 홍*동\n2,500원 12/04 14:37"
        assertEquals(text, RcsBody.toPlainText(text))
    }

    @Test
    fun `리치 카드 JSON 에서 글자만 뽑아 결제로 읽는다`() {
        val json = """{"message":{"generalPurposeCard":{"layout":{"cardOrientation":"VERTICAL"},"content":{
            "title":"알림","description":"신한복지(0123)승인 홍*동\n2,500원 12/04 14:37\n주식회사 굿플레이스\n잔액19,624원",
            "media":{"mediaUrl":"https://example.com/a.png","height":"SHORT_HEIGHT"}}}}}"""
        val plain = RcsBody.toPlainText(json)
        assertEquals("알림\n신한복지(0123)승인 홍*동\n2,500원 12/04 14:37\n주식회사 굿플레이스\n잔액19,624원", plain)
        val p = parser.parse(SourceKind.SMS, null, null, plain, now)!!
        assertEquals(2_500L, p.amount)
        assertEquals("주식회사 굿플레이스", p.merchant)
    }

    @Test
    fun `항목과 값이 따로 든 JSON`() {
        val json = """{"title":"승인","items":[{"label":"금액","value":"45,000원"},{"label":"카드","value":"하나0*5*"},
            {"label":"사용처","value":"한국공항공사김포"},{"label":"거래시간","value":"12/02 23:02"},{"label":"누적금액","value":"2,620,501원"}],
            "button":{"text":"이용내역확인","url":"https://example.com"}}"""
        val p = parser.parse(SourceKind.SMS, null, null, RcsBody.toPlainText(json), now)!!
        assertEquals(45_000L, p.amount)
        assertEquals("한국공항공사김포", p.merchant)
        assertEquals("하나카드", p.institution)
    }

    @Test
    fun `유니코드 이스케이프`() {
        assertEquals("승인", RcsBody.toPlainText("""{"title":"\uc2b9\uc778"}"""))
    }

    @Test
    fun `모양 설정값은 가맹점으로 읽지 않는다`() {
        // 실제 기기에서 가맹점 자리에 "textStart"가 나왔다
        val json = """{"title":"승인","rows":[{"text":"금액","textAlignment":"textStart"},{"text":"1,500원","align":"textEnd"},
            {"text":"카드"},{"text":"하나0*5*"},{"text":"거래시간"},{"text":"11/02 09:29"},{"widget":"textStart"},
            {"text":"사용처"},{"text":"NETFLIX"}]}"""
        val plain = RcsBody.toPlainText(json)
        assertEquals(false, plain.contains("textStart"))
        val p = parser.parse(SourceKind.SMS, null, null, plain, now)!!
        assertEquals(1_500L, p.amount)
        assertEquals("NETFLIX", p.merchant)
    }

    @Test
    fun `화면 구성 정보(widget TextView)는 읽지 않는다`() {
        // 실제 기기에서 가맹점 자리에 "TextView"가 나왔다
        val json = """{"widget":"LinearLayout","children":[{"widget":"TextView","text":"승인"},
            {"widget":"TextView","text":"금액"},{"widget":"TextView","text":"1,500원"},
            {"widget":"TextView","text":"카드"},{"widget":"TextView","text":"하나0*5*"},
            {"widget":"TextView","text":"사용처"},{"widget":"TextView","text":"GS25"},
            {"widget":"TextView","text":"거래시간"},{"widget":"TextView","text":"11/02 09:29"}]}"""
        val plain = RcsBody.toPlainText(json)
        assertEquals(false, plain.contains("TextView"))
        val p = parser.parse(SourceKind.SMS, null, null, plain, now)!!
        assertEquals("GS25", p.merchant)
        assertEquals(1_500L, p.amount)
    }
}
