package com.dokkl.gagyebu.domain.insight

import com.dokkl.gagyebu.util.formatWon
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToLong

/**
 * 저금이 리포트: 숫자는 모두 여기서 계산하고, 저금이 말투(해요체) 문장으로 만든다.
 * 진행 중인 달은 지난달의 "같은 기간"(1일~오늘과 같은 날)과 비교해야 공평하다.
 */
object MonthlyReportBuilder {
    private const val MAX_LINES = 4
    /** 카테고리 증가를 언급할 최소 금액·비율 */
    private const val NOTABLE_INCREASE_WON = 10_000L
    private const val NOTABLE_INCREASE_RATIO = 0.3
    /** 예상 지출은 이만큼 지나야 믿을 만하다 */
    private const val MIN_DAYS_FOR_PACE = 5

    /**
     * @param month 리포트할 달
     * @param current 그 달의 지출
     * @param previous 지난달 지출 (전체)
     * @param today 오늘. month 가 이번 달이면 오늘까지만 본다
     */
    fun build(month: YearMonth, current: List<InsightTx>, previous: List<InsightTx>, today: LocalDate): MonthlyReport? {
        if (current.isEmpty()) return null
        val ongoing = YearMonth.from(today) == month
        val lastDay = if (ongoing) today.dayOfMonth else month.lengthOfMonth()

        val total = current.sumOf { it.amount }
        // 지난달의 같은 기간 (지난달이 더 짧으면 말일까지)
        val prevMonth = month.minusMonths(1)
        val prevPeriod = if (ongoing) previous.filter { it.date.dayOfMonth <= lastDay } else previous
        val prevTotal = prevPeriod.sumOf { it.amount }
        val comparable = prevTotal > 0

        val periodWord = if (ongoing) "이번 달 지금까지" else "${month.monthValue}월에는"
        val prevWord = if (ongoing) "지난달 같은 기간" else "${prevMonth.monthValue}월"

        val headline = "$periodWord ${formatWon(total)} 썼어요"
        val lines = mutableListOf<String>()

        if (comparable) {
            val diff = total - prevTotal
            lines += when {
                diff < 0 -> "${prevWord}보다 ${formatWon(-diff)} 덜 썼어요. 잘하고 있어요 👏"
                diff > 0 -> "${prevWord}보다 ${formatWon(diff)} 더 썼어요."
                else -> "${prevWord}와 똑같이 썼어요."
            }
        }

        // 가장 많이 쓴 카테고리
        val byCategory = current.groupBy { it.categoryId }
        val top = byCategory.maxByOrNull { (_, list) -> list.sumOf { it.amount } }!!.value
        val topSum = top.sumOf { it.amount }
        lines += "가장 많이 쓴 곳은 ${label(top.first())}${copula(top.first().categoryName)}. ${formatWon(topSum)}, 전체의 ${topSum * 100 / total}%예요."

        // 가장 많이 늘어난 카테고리
        if (comparable) {
            val prevByCategory = prevPeriod.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amount } }
            byCategory.map { (id, list) -> Triple(list.first(), list.sumOf { it.amount }, prevByCategory[id] ?: 0L) }
                .filter { (_, now, before) ->
                    before > 0 && now - before >= NOTABLE_INCREASE_WON && (now - before).toDouble() / before >= NOTABLE_INCREASE_RATIO
                }
                .maxByOrNull { (_, now, before) -> now - before }
                ?.let { (tx, now, before) ->
                    lines += "${label(tx)} 지출이 ${formatWon(now - before)} 늘었어요 (+${(now - before) * 100 / before}%)."
                }
        }

        // 이 속도면 (진행 중인 달)
        if (ongoing && lastDay >= MIN_DAYS_FOR_PACE && lastDay < month.lengthOfMonth()) {
            val projected = (total.toDouble() / lastDay * month.lengthOfMonth() / 1000).roundToLong() * 1000
            lines += "이 속도면 이번 달은 약 ${formatWon(projected)} 쓰게 돼요."
        }

        // 지출 없는 날
        val spentDays = current.map { it.date.dayOfMonth }.toSet().size
        val noSpendDays = lastDay - spentDays
        if (noSpendDays > 0) lines += "돈을 안 쓴 날이 ${noSpendDays}일 있었어요 🌱"

        return MonthlyReport(
            headline = headline,
            lines = lines.take(MAX_LINES),
            spentLess = if (comparable) total < prevTotal else null,
        )
    }

    /** 받침이 있으면 "이에요", 없으면 "예요" (식비예요, 교통이에요) */
    internal fun copula(word: String): String {
        val last = word.trim().lastOrNull() ?: return "예요"
        val hasBatchim = last in '가'..'힣' && (last - '가') % 28 != 0
        return if (hasBatchim) "이에요" else "예요"
    }

    private fun label(tx: InsightTx): String =
        if (tx.categoryEmoji.isBlank()) tx.categoryName else "${tx.categoryEmoji} ${tx.categoryName}"
}
