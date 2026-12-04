package com.dokkl.gagyebu.util

import com.dokkl.gagyebu.data.local.TransactionEntity

/** "할부 2/3" 또는 "3개월 할부" */
fun TransactionEntity.installmentLabel(): String? {
    val months = installmentMonths ?: return null
    return if (installmentIndex != null) "할부 $installmentIndex/$months" else "${months}개월 할부"
}

/** "USD 12.99" */
fun TransactionEntity.foreignLabel(): String? {
    val currency = foreignCurrency ?: return null
    return "$currency ${foreignAmount.orEmpty()}"
}

/** "신용카드" 등. 지정하지 않았으면 null */
fun TransactionEntity.paymentMethodLabel(): String? = paymentMethod?.label

/** 해외 결제로 원화 금액이 아직 정해지지 않았는지 */
val TransactionEntity.needsKrwAmount: Boolean
    get() = amount == 0L && !isCancellation
