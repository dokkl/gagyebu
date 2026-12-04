package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.PaymentMethod
import com.dokkl.gagyebu.domain.TransactionType
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 흐름: PaymentNotificationListener
 *   → (허용 목록 패키지인지 검사, 아니면 즉시 폐기)
 *   → PaymentParser 로 파싱
 *   → CaptureProcessor: 중복 제거, 카테고리 추측
 *   → TransactionStatus.PENDING 으로 저장 (확인 대기함)
 */
data class ParsedPayment(
    val type: TransactionType,
    /** 원화 금액. 해외 결제로 원화가 알림에 없으면 null */
    val amount: Long?,
    val merchant: String?,
    val occurredAt: LocalDateTime,
    val isCancellation: Boolean,
    val institution: String,
    val rawText: String,
    val foreign: ForeignAmount? = null,
    /** 할부 개월 수 (2 이상). 일시불이면 null */
    val installmentMonths: Int? = null,
    val paymentMethod: PaymentMethod? = null,
) {
    fun occurredAtMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        occurredAt.atZone(zone).toInstant().toEpochMilli()

    /**
     * 같은 알림이 다시 올라오는 경우(알림 갱신)를 막는 키. 문구가 완전히 같으면 같은 키.
     * 경로가 다른 중복(문자 + 앱 푸시)은 CaptureProcessor 에서 금액·시각으로 따로 거른다.
     */
    fun dedupKey(): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(rawText.trim().toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}

interface PaymentParser {
    /** 허용 목록에 없는 패키지이거나 결제 알림이 아니면 null */
    fun parse(packageName: String, title: String?, text: String, postedAt: LocalDateTime): ParsedPayment?

    /** 패키지 없이 원문만으로 파싱 (설정 화면의 인식 테스트용) */
    fun parse(kind: SourceKind, sourceLabel: String?, title: String?, text: String, postedAt: LocalDateTime): ParsedPayment?
}
