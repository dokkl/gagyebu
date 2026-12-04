package com.dokkl.gagyebu.data.repository

import com.dokkl.gagyebu.data.local.CategoryDao
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.local.TransactionDao
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.domain.CategorySum
import com.dokkl.gagyebu.domain.MonthTotal
import com.dokkl.gagyebu.domain.MonthlySummary
import com.dokkl.gagyebu.domain.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

/** Spring 의 Service 계층과 비슷한 역할. ViewModel 은 DAO 를 직접 보지 않는다. */
@Singleton
class LedgerRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
) {
    fun observeTransactions(month: YearMonth): Flow<List<TransactionWithCategory>> =
        transactionDao.observeConfirmed(month.atDay(1), month.atEndOfMonth())

    fun observeSummary(month: YearMonth): Flow<MonthlySummary> =
        transactionDao.observeTypeTotals(month.atDay(1), month.atEndOfMonth()).map { rows ->
            MonthlySummary(
                income = rows.firstOrNull { it.type == TransactionType.INCOME }?.total ?: 0,
                expense = rows.firstOrNull { it.type == TransactionType.EXPENSE }?.total ?: 0,
            )
        }

    fun observeCategorySums(type: TransactionType, month: YearMonth): Flow<List<CategorySum>> =
        transactionDao.observeCategoryTotals(type, month.atDay(1), month.atEndOfMonth()).map { rows ->
            rows.map { CategorySum(it.categoryId, it.name, it.color, it.total) }
        }

    /** [endMonth] 를 포함한 최근 [months]개월 합계. 내역이 없는 달은 0 으로 채운다. */
    fun observeMonthTotals(type: TransactionType, endMonth: YearMonth, months: Int = 6): Flow<List<MonthTotal>> {
        val startMonth = endMonth.minusMonths((months - 1).toLong())
        return transactionDao.observeMonthTotals(type, startMonth.atDay(1), endMonth.atEndOfMonth()).map { rows ->
            val byMonth = rows.associate { YearMonth.parse(it.yearMonth) to it.total }
            (0 until months).map { i ->
                val ym = startMonth.plusMonths(i.toLong())
                MonthTotal(ym, byMonth[ym] ?: 0)
            }
        }
    }

    fun observeCategories(type: TransactionType): Flow<List<CategoryEntity>> =
        categoryDao.observeByType(type)

    suspend fun findTransaction(id: Long): TransactionWithCategory? = transactionDao.findById(id)

    suspend fun save(entity: TransactionEntity) {
        if (entity.id == 0L) transactionDao.insert(entity) else transactionDao.update(entity)
    }

    suspend fun delete(entity: TransactionEntity) = transactionDao.delete(entity)
}
