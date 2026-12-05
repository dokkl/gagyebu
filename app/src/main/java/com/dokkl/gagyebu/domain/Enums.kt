package com.dokkl.gagyebu.domain

enum class TransactionType { INCOME, EXPENSE }

/** 내역이 어디서 들어왔는지. 자동 인식 품질을 측정할 때도 쓴다. */
enum class TransactionSource {
    MANUAL,
    NOTIFICATION,

    /** 지난 문자 가져오기, 붙여넣기·공유 */
    IMPORT,
}

/** 자동 인식된 내역은 PENDING(확인 대기함)으로 들어오고, 사용자가 확정하면 CONFIRMED 가 된다. */
enum class TransactionStatus { PENDING, CONFIRMED }

enum class PaymentMethod(val label: String) {
    CREDIT_CARD("신용카드"),
    CHECK_CARD("체크카드"),

    /** 계좌이체, 자동이체, 입출금 */
    BANK("계좌"),
    CASH("현금"),
}
