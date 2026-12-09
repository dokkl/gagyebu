package com.dokkl.gagyebu.data

import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.repository.ClearScope
import com.dokkl.gagyebu.data.repository.MonthClearPlanner
import com.dokkl.gagyebu.domain.TransactionSource
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class MonthClearPlannerTest {
    private val dec = LocalDate.of(2026, 12, 5)

    private fun tx(
        id: Long,
        source: TransactionSource,
        amount: Long = 1_000,
        type: TransactionType = TransactionType.EXPENSE,
        status: TransactionStatus = TransactionStatus.CONFIRMED,
        groupId: Long? = null,
        index: Int? = null,
    ) = TransactionEntity(
        id = id, type = type, amount = amount, categoryId = 1, date = dec, source = source, status = status,
        installmentGroupId = groupId, installmentIndex = index,
    )

    @Test
    fun `자동 기록만 지우면 직접 입력은 남는다`() {
        val month = listOf(
            tx(1, TransactionSource.NOTIFICATION),
            tx(2, TransactionSource.IMPORT, status = TransactionStatus.PENDING),
            tx(3, TransactionSource.MANUAL),
        )
        val plan = MonthClearPlanner.plan(month, ClearScope.AUTO_ONLY)
        assertEquals(listOf(1L, 2L), plan.rowIds.sorted())
        assertEquals(1, plan.pendingCount)
    }

    @Test
    fun `전체를 고르면 직접 입력도 지운다`() {
        val month = listOf(tx(1, TransactionSource.NOTIFICATION), tx(3, TransactionSource.MANUAL))
        assertEquals(listOf(1L, 3L), MonthClearPlanner.plan(month, ClearScope.ALL).rowIds.sorted())
    }

    @Test
    fun `이 달에 산 할부는 다른 달 회차까지 묶음째 지우고, 지난 할부의 이번 달 회차는 남긴다`() {
        val month = listOf(
            tx(10, TransactionSource.NOTIFICATION, amount = 30_000, groupId = 10, index = 1), // 이 달에 산 할부 1회차
            tx(20, TransactionSource.NOTIFICATION, amount = 50_000, groupId = 7, index = 2), // 지난달에 산 할부 2회차
        )
        val plan = MonthClearPlanner.plan(month, ClearScope.AUTO_ONLY)
        assertEquals(listOf(10L), plan.rowIds)
        assertEquals(listOf(10L), plan.installmentGroupIds)
    }

    @Test
    fun `건수와 합계는 이 달에 보이는 금액 기준`() {
        val month = listOf(
            tx(1, TransactionSource.NOTIFICATION, amount = 5_500),
            tx(2, TransactionSource.NOTIFICATION, amount = 2_000),
            tx(3, TransactionSource.IMPORT, amount = 100_000, type = TransactionType.INCOME),
        )
        val plan = MonthClearPlanner.plan(month, ClearScope.AUTO_ONLY)
        assertEquals(3, plan.count)
        assertEquals(7_500L, plan.expense)
        assertEquals(100_000L, plan.income)
    }
}
