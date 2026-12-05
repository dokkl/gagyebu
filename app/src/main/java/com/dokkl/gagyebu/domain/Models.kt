package com.dokkl.gagyebu.domain

import java.time.YearMonth

data class MonthlySummary(val income: Long = 0, val expense: Long = 0) {
    val balance: Long get() = income - expense
}

data class CategorySum(
    val categoryId: Long,
    val name: String,
    val color: Long,
    val emoji: String,
    val total: Long,
)

data class MonthTotal(val yearMonth: YearMonth, val total: Long)

/** 결제수단별 합계. method 가 null 이면 "미지정" */
data class MethodSum(val method: PaymentMethod?, val total: Long)

/** 화면 테마. SYSTEM 이면 기기의 다크 모드 설정을 따른다. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }
