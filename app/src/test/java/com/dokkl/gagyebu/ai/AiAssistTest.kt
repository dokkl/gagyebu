package com.dokkl.gagyebu.ai

import androidx.test.core.app.ApplicationProvider
import com.dokkl.gagyebu.capture.AppSettings
import com.dokkl.gagyebu.domain.PaymentMethod
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime

// 코루틴 테스트는 메서드 이름이 클래스 파일 이름이 되므로 영문 이름을 쓴다 (한글 파일 이름을 못 쓰는 환경이 있다)
/** 가짜 모델로 "언제 AI 를 부르고, 답을 어떻게 걸러 쓰는지"를 검증한다 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiAssistTest {
    private class FakeAi(var status: AiStatus = AiStatus.AVAILABLE, var answer: String? = null) : OnDeviceAi {
        var calls = 0
        override suspend fun status() = status
        override suspend fun download() = true
        override suspend fun generate(prompt: String): String? { calls++; return answer }
    }

    private lateinit var settings: AppSettings
    private val ai = FakeAi()
    private val now = LocalDateTime.of(2026, 12, 7, 20, 0)
    private val categories = listOf("식비", "교통", "쇼핑")
    private val toss = "viva.republica.toss"

    @Before
    fun setUp() {
        settings = AppSettings(ApplicationProvider.getApplicationContext())
        settings.setAiEnabled(true)
    }

    /** 설정이 꺼져 있거나 모델이 없으면 부르지 않는다 */
    @Test
    fun notCalledWhenDisabledOrModelMissing() = runBlocking {
        ai.answer = "식비"
        settings.setAiEnabled(false)
        assertNull(AiAssist(ai, settings).suggestCategory("우아한형제들", categories))
        settings.setAiEnabled(true)
        ai.status = AiStatus.DOWNLOADABLE
        assertNull(AiAssist(ai, settings).suggestCategory("우아한형제들", categories))
        assertEquals(0, ai.calls)
    }

    /** 카테고리 추천은 가맹점마다 한 번만 묻는다 */
    @Test
    fun categoryAskedOncePerMerchant() = runBlocking {
        ai.answer = "식비"
        val assist = AiAssist(ai, settings)
        assertEquals("식비", assist.suggestCategory("우아한형제들", categories))
        assertEquals("식비", assist.suggestCategory("우아한형제들", categories))
        assertEquals(1, ai.calls)
        ai.answer = "금융" // 목록에 없는 답
        assertNull(assist.suggestCategory("비바리퍼블리카", categories))
    }

    /** 못 읽은 결제 알림을 읽어 확인 대기용 결제로 만든다 */
    @Test
    fun unknownPaymentNotificationBecomesPending() = runBlocking {
        ai.answer = """{"payment":true,"amount":3200,"merchant":"GS25 역삼점","type":"expense","cancel":false}"""
        val p = AiAssist(ai, settings).parseUnknown(toss, "토스뱅크 체크카드", "GS25 역삼점 3,200원 썼어요 결제", now)!!
        assertEquals(3_200L, p.amount)
        assertEquals("GS25 역삼점", p.merchant)
        assertEquals("토스뱅크", p.institution)
        assertEquals(PaymentMethod.CHECK_CARD, p.paymentMethod)
        assertEquals(true, p.aiParsed)
        assertEquals(now, p.occurredAt)
    }

    /** 결제처럼 보이지 않거나 기록하지 않기로 한 알림은 묻지도 않는다 */
    @Test
    fun nonPaymentOrIgnoredIsNeverAsked() = runBlocking {
        ai.answer = """{"payment":true,"amount":1000,"merchant":null,"type":"expense"}"""
        val assist = AiAssist(ai, settings)
        assertNull(assist.parseUnknown(toss, "토스", "오늘의 행운 퀴즈가 도착했어요", now))
        assertNull(assist.parseUnknown(toss, "토스뱅크", "편의점에서 결제하면 1,000원 캐시백", now))
        assertNull(assist.parseUnknown("com.unknown.app", "알림", "1,000원 결제", now))
        assertNull(assist.parseUnknown("com.kakao.talk", "친구", "어제 1,000원 결제했어", now)) // 금융기관 채널이 아님
        assertEquals(0, ai.calls)
    }

    private val parser = com.dokkl.gagyebu.capture.KoreanPaymentParser()

    /** 규칙으로 금액은 읽었지만 가맹점이 비면, AI 에게 가맹점만 물어 채운다 */
    @Test
    fun missingMerchantFilledFromText() = runBlocking {
        val p = parser.parse("com.hyundaicard.appcard", "현대카드", "15,000원 결제되었습니다. 올리브영 강남점", now)!!
        assertNull(p.merchant)
        ai.answer = """{"payment":true,"amount":15000,"merchant":"올리브영 강남점","type":"expense","cancel":false}"""
        val filled = AiAssist(ai, settings).fillMerchant(p)
        assertEquals("올리브영 강남점", filled.merchant)
        assertEquals(true, filled.aiMerchant)
        assertEquals(15_000L, filled.amount) // 금액 등 규칙 결과는 그대로
    }

    /** 글에 없는 이름, 금액이 다른 답, 기관 이름은 버린다. 이미 가맹점이 있으면 묻지 않는다 */
    @Test
    fun aiMerchantRejectedWhenNotTrustworthy() = runBlocking {
        val assist = AiAssist(ai, settings)
        val p = parser.parse("com.hyundaicard.appcard", "현대카드", "15,000원 결제되었습니다. 올리브영 강남점", now)!!
        ai.answer = """{"payment":true,"amount":15000,"merchant":"스타벅스","type":"expense"}"""
        assertNull(assist.fillMerchant(p).merchant) // 글에 없는 이름
        ai.answer = """{"payment":true,"amount":5000,"merchant":"올리브영 강남점","type":"expense"}"""
        assertNull(assist.fillMerchant(p).merchant) // 금액이 다르면 다른 거래를 읽은 것
        ai.answer = """{"payment":true,"amount":15000,"merchant":"현대카드","type":"expense"}"""
        assertNull(assist.fillMerchant(p).merchant) // 카드사·은행 이름은 가맹점이 아니다

        val calls = ai.calls
        val known = parser.parse("com.hyundaicard.appcard", "현대카드", "스타벅스에서 5,500원 결제", now)!!
        assertEquals("스타벅스", assist.fillMerchant(known).merchant)
        assertEquals(calls, ai.calls)
    }
}
