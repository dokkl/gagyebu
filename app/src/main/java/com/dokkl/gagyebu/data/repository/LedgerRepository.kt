package com.dokkl.gagyebu.data.repository

import com.dokkl.gagyebu.data.local.CategoryDao
import com.dokkl.gagyebu.capture.CategoryGuesser
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.local.MerchantCategoryRule
import com.dokkl.gagyebu.data.local.MerchantRuleDao
import com.dokkl.gagyebu.data.local.TransactionDao
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.domain.CategorySum
import com.dokkl.gagyebu.domain.MonthTotal
import com.dokkl.gagyebu.domain.MonthlySummary
import com.dokkl.gagyebu.domain.TransactionSource
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

/** Spring 의 Service 계층과 비슷한 역할. ViewModel 은 DAO 를 직접 보지 않는다. */
@Singleton
class LedgerRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val merchantRuleDao: MerchantRuleDao,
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
        learnMerchantRule(entity)
    }

    suspend fun delete(entity: TransactionEntity) = transactionDao.delete(entity)

    // ---------- 확인 대기함 ----------

    fun observePending(): Flow<List<TransactionWithCategory>> = transactionDao.observePending()

    fun observePendingCount(): Flow<Int> = transactionDao.observePendingCount()

    /**
     * 자동 인식 내역을 확정한다.
     * - 일반 내역: CONFIRMED 로 바꾸고 가맹점 → 카테고리 규칙을 학습한다.
     * - 승인취소: 원거래와 취소 내역을 함께 삭제한다.
     */
    suspend fun confirm(entity: TransactionEntity) {
        if (entity.isCancellation) {
            entity.cancelsTransactionId?.let { transactionDao.deleteById(it) }
            transactionDao.delete(entity)
            return
        }
        val confirmed = entity.copy(status = TransactionStatus.CONFIRMED)
        transactionDao.update(confirmed)
        learnMerchantRule(confirmed)
    }

    suspend fun confirmAll(entities: List<TransactionEntity>) = entities.forEach { confirm(it) }

    // ---------- 자동 인식 저장 ----------

    suspend fun existsSimilar(type: TransactionType, amount: Long, isCancellation: Boolean, from: Long, to: Long): Boolean =
        transactionDao.existsSimilar(type, amount, isCancellation, from, to)

    suspend fun findCancelTarget(amount: Long, merchant: String?, since: LocalDate): TransactionEntity? =
        transactionDao.findCancelTarget(amount, merchant, since)
            ?: if (merchant != null) transactionDao.findCancelTarget(amount, null, since) else null

    /** @return 새 id, dedupKey 가 겹쳐 무시되면 -1 */
    suspend fun insertCaptured(entity: TransactionEntity): Long = transactionDao.insertIgnore(entity)

    /** 학습된 규칙 → 키워드 추측 → "기타" 순서로 카테고리를 정한다. */
    suspend fun resolveCategoryId(merchant: String?, type: TransactionType): Long {
        merchant?.let { m ->
            merchantRuleDao.findCategoryId(m)
                ?.let { categoryDao.findById(it) }
                ?.takeIf { it.type == type }
                ?.let { return it.id }
        }
        CategoryGuesser.guess(merchant, type)
            ?.let { categoryDao.findIdByName(it, type) }
            ?.let { return it }
        return categoryDao.findIdByName(CategoryGuesser.fallback(type), type)
            ?: categoryDao.firstIdByType(type)
            ?: error("$type 카테고리가 하나도 없습니다")
    }

    private suspend fun learnMerchantRule(entity: TransactionEntity) {
        val merchant = entity.merchant ?: return
        if (entity.source != TransactionSource.NOTIFICATION || entity.status != TransactionStatus.CONFIRMED) return
        merchantRuleDao.upsert(MerchantCategoryRule(merchant = merchant, categoryId = entity.categoryId))
    }
}
