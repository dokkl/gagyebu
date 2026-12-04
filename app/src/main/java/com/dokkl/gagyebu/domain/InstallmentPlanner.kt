package com.dokkl.gagyebu.domain

import java.time.LocalDate

data class InstallmentPart(val index: Int, val date: LocalDate, val amount: Long)

object InstallmentPlanner {
    /**
     * 할부 금액을 매월로 나눈다. 나누어떨어지지 않는 나머지는 첫 달에 더한다 (카드사 관행).
     * 날짜는 결제일 기준 매월 같은 날이며, 없는 날(1/31 → 2월)은 그 달 말일로 맞춘다.
     * 실제 청구는 카드 결제일에 되지만, 가계부에서는 "언제 쓴 돈인가"를 기준으로 기록한다.
     */
    fun split(total: Long, months: Int, start: LocalDate): List<InstallmentPart> {
        require(months >= 2) { "할부는 2개월 이상" }
        val base = total / months
        val remainder = total - base * months
        return (0 until months).map { i ->
            InstallmentPart(
                index = i + 1,
                date = start.plusMonths(i.toLong()),
                amount = if (i == 0) base + remainder else base,
            )
        }
    }
}
