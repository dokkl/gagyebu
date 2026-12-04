package com.dokkl.gagyebu.capture

import com.dokkl.gagyebu.domain.PaymentMethod

/**
 * 알림에서 결제수단을 판별한다.
 * 1. "체크"가 있으면 체크카드 (체크승인, KB국민체크, 체크카드출금 등)
 * 2. 할부이거나 "신용"이 있으면 신용카드 (체크카드는 할부가 없다)
 * 3. 카드사 알림이면 신용카드 (카드사 체크카드는 대부분 "체크"를 표기한다)
 * 4. 은행 알림이면 계좌 (입출금·이체)
 * 5. 페이 앱 등 판별할 수 없으면 null (사용자가 직접 지정)
 */
object PaymentMethodDetector {
    fun detect(institution: String, text: String, installmentMonths: Int?): PaymentMethod? = when {
        text.contains("체크") -> PaymentMethod.CHECK_CARD
        installmentMonths != null || text.contains("신용") -> PaymentMethod.CREDIT_CARD
        institution.endsWith("카드") -> PaymentMethod.CREDIT_CARD
        institution.endsWith("은행") || institution.endsWith("뱅크") -> PaymentMethod.BANK
        else -> null
    }
}
