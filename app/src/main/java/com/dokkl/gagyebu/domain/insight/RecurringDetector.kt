package com.dokkl.gagyebu.domain.insight

import java.time.LocalDate
import java.time.YearMonth

/**
 * 구독·월세·통신비처럼 매달 비슷한 날, 비슷한 금액으로 나가는 지출을 찾는다.
 *
 * 조건 (가맹점별):
 * - 서로 다른 달 [MIN_MONTHS]개 이상에 나왔고, 그 달들이 연속이다 (한 달 빠지면 끊긴 것으로 본다)
 * - 금액이 가장 최근 금액의 ±[AMOUNT_TOLERANCE] 안이다 (요금 인상 정도는 허용)
 * - 결제일이 서로 [DAY_TOLERANCE]일 안이다 (주말·월말 밀림 허용)
 * - 마지막 결제가 [ACTIVE_DAYS]일 안이다 (해지한 구독은 빼기)
 * - 한 달에 여러 번 나오는 가맹점(편의점, 카페)은 구독이 아니므로 뺀다
 */
object RecurringDetector {
    const val MIN_MONTHS = 3
    const val AMOUNT_TOLERANCE = 0.15
    const val DAY_TOLERANCE = 5
    const val ACTIVE_DAYS = 45L

    fun detect(txs: List<InsightTx>, today: LocalDate): List<RecurringExpense> =
        txs.asSequence()
            .filter { !it.isInstallment && it.amount > 0 }
            .mapNotNull { tx -> normalizeMerchant(tx.merchant)?.let { it to tx } }
            .groupBy({ it.first }, { it.second })
            .values
            .mapNotNull { evaluate(it, today) }
            .sortedBy { it.nextDate }

    private fun evaluate(group: List<InsightTx>, today: LocalDate): RecurringExpense? {
        val byMonth = group.groupBy { YearMonth.from(it.date) }
        // 한 달에 두 번 이상 = 자주 가는 가게
        if (byMonth.values.any { it.size > 1 }) return null

        // 가장 최근 달부터 거꾸로, 연속된 달만
        val months = byMonth.keys.sortedDescending()
        val streak = months.zipWithNext().takeWhile { (a, b) -> b == a.minusMonths(1) }.size + 1
        if (streak < MIN_MONTHS) return null
        val recent = months.take(streak).map { byMonth.getValue(it).single() }

        val latest = recent.first()
        if (latest.date.isBefore(today.minusDays(ACTIVE_DAYS))) return null

        val base = latest.amount.toDouble()
        if (recent.any { kotlin.math.abs(it.amount - base) > base * AMOUNT_TOLERANCE }) return null

        val days = recent.map { it.date.dayOfMonth }
        if (!daysClose(days)) return null

        val day = days.sorted()[days.size / 2]
        return RecurringExpense(
            merchant = latest.merchant!!.trim(),
            categoryEmoji = latest.categoryEmoji,
            amount = latest.amount,
            dayOfMonth = day,
            months = streak,
            lastDate = latest.date,
            nextDate = nextOccurrence(latest.date, day),
        )
    }

    /** 결제일이 서로 가까운지. 31일과 1일처럼 월말·월초에 걸친 경우도 가깝다고 본다. */
    private fun daysClose(days: List<Int>): Boolean {
        fun dist(a: Int, b: Int): Int { val d = kotlin.math.abs(a - b); return minOf(d, 31 - d) }
        return days.all { a -> days.all { b -> dist(a, b) <= DAY_TOLERANCE } }
    }

    private fun nextOccurrence(last: LocalDate, day: Int): LocalDate {
        val next = YearMonth.from(last).plusMonths(1)
        return next.atDay(minOf(day, next.lengthOfMonth()))
    }
}
