package com.dokkl.gagyebu.domain

import java.time.YearMonth

data class MonthlySummary(val income: Long = 0, val expense: Long = 0) {
    val balance: Long get() = income - expense
}

data class CategorySum(
    val categoryId: Long,
    val name: String,
    val color: Long,
    val total: Long,
)

data class MonthTotal(val yearMonth: YearMonth, val total: Long)
