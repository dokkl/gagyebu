package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.TransactionType
import java.time.LocalDateTime

/**
 * 2단계(자동 인식)용 뼈대.
 *
 * 흐름: NotificationListenerService
 *   → (허용 목록 패키지인지 검사, 아니면 즉시 폐기)
 *   → PaymentParser 로 파싱
 *   → dedupKey 로 중복 제거
 *   → TransactionStatus.PENDING 으로 저장 (확인 대기함)
 */
data class ParsedPayment(
    val type: TransactionType,
    val amount: Long,
    val merchant: String?,
    val occurredAt: LocalDateTime,
    val isCancellation: Boolean,
    val sourcePackage: String,
    val rawText: String,
) {
    /** SMS·앱 푸시·알림톡으로 같은 결제가 여러 번 들어오는 것을 막는 키 (금액 + 가맹점 + 분 단위 시각) */
    fun dedupKey(): String = "$amount|${merchant.orEmpty()}|${occurredAt.withSecond(0).withNano(0)}"
}

interface PaymentParser {
    /** 이 파서가 처리할 알림인지 (발신 패키지, 제목 등으로 판단) */
    fun supports(packageName: String, title: String?): Boolean

    /** 결제 알림이 아니면 null */
    fun parse(packageName: String, title: String?, text: String, postedAt: LocalDateTime): ParsedPayment?
}
