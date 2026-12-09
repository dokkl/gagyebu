package com.dokkl.gagyebu.data.repository

import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.domain.TransactionSource
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType

/** 한 달 내역을 지울 때 어디까지 지울지 */
enum class ClearScope {
    /** 알림·문자 가져오기로 들어온 기록만. 직접 입력한 기록은 다시 가져올 수 없으니 남긴다 */
    AUTO_ONLY,

    /** 직접 입력한 기록까지 모두 */
    ALL,
}

/**
 * 지울 대상. 건수·합계는 화면에서 확인받을 때 보여 준다.
 * @property rowIds 이 달에 있는 지울 내역 id
 * @property installmentGroupIds 묶음째 지울 할부 (다른 달 회차 포함)
 */
data class MonthClearPlan(
    val rowIds: List<Long>,
    val installmentGroupIds: List<Long>,
    val count: Int,
    val pendingCount: Int,
    val expense: Long,
    val income: Long,
) {
    val isEmpty: Boolean get() = rowIds.isEmpty()
}

object MonthClearPlanner {
    /**
     * [inMonth]: 그 달 날짜의 모든 내역 (확인 대기 포함).
     * - 이 달에 산 할부(1회차)는 다른 달 회차까지 묶음째 지운다. 다시 가져오면 묶음이 새로 생기기 때문이다.
     * - 지난달에 산 할부의 이번 달 회차는 이 달의 결제가 아니므로 남긴다.
     */
    fun plan(inMonth: List<TransactionEntity>, scope: ClearScope): MonthClearPlan {
        val targets = inMonth.filter { tx ->
            val inScope = scope == ClearScope.ALL || tx.source != TransactionSource.MANUAL
            val laterInstallment = tx.installmentGroupId != null && tx.installmentGroupId != tx.id
            inScope && !laterInstallment
        }
        return MonthClearPlan(
            rowIds = targets.map { it.id },
            installmentGroupIds = targets.filter { it.installmentGroupId == it.id }.map { it.id },
            count = targets.size,
            pendingCount = targets.count { it.status == TransactionStatus.PENDING },
            expense = targets.filter { it.type == TransactionType.EXPENSE && !it.isCancellation }.sumOf { it.amount },
            income = targets.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
        )
    }
}
