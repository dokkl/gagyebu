package com.dokkl.gagyebu.data.repository

import com.dokkl.gagyebu.data.local.CategoryDao
import androidx.room.withTransaction
import com.dokkl.gagyebu.capture.AppSettings
import com.dokkl.gagyebu.capture.CategoryGuesser
import com.dokkl.gagyebu.data.local.AppDatabase
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.local.MerchantCategoryRule
import com.dokkl.gagyebu.data.local.MerchantRuleDao
import com.dokkl.gagyebu.data.local.TransactionDao
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.domain.CategorySum
import com.dokkl.gagyebu.domain.InstallmentPlanner
import com.dokkl.gagyebu.domain.MethodSum
import com.dokkl.gagyebu.domain.MonthTotal
import com.dokkl.gagyebu.domain.TransactionSource
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.domain.insight.InsightTx
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    private val db: AppDatabase,
    private val settings: AppSettings,
) {
    fun observeTransactions(month: YearMonth): Flow<List<TransactionWithCategory>> =
        transactionDao.observeConfirmed(month.atDay(1), month.atEndOfMonth())


    fun observeTransactionsByCategory(categoryId: Long, month: YearMonth): Flow<List<TransactionWithCategory>> =
        transactionDao.observeConfirmedByCategory(categoryId, month.atDay(1), month.atEndOfMonth())

    fun observeCategory(id: Long): Flow<CategoryEntity?> = categoryDao.observeById(id)

    /** 저금이 리포트용 확정 지출 (취소 제외) */
    fun observeExpensesForInsights(start: LocalDate, end: LocalDate): Flow<List<InsightTx>> =
        transactionDao.observeConfirmed(start, end).map { rows ->
            rows.filter { it.transaction.type == TransactionType.EXPENSE && !it.transaction.isCancellation }
                .map { (tx, category) ->
                    InsightTx(
                        id = tx.id,
                        date = tx.date,
                        amount = tx.amount,
                        merchant = tx.merchant,
                        categoryId = category.id,
                        categoryName = category.name,
                        categoryEmoji = category.emoji,
                        occurredAt = tx.occurredAt,
                        createdAt = tx.createdAt,
                        isInstallment = tx.installmentMonths != null,
                    )
                }
        }

    fun observeCategorySums(type: TransactionType, month: YearMonth): Flow<List<CategorySum>> =
        transactionDao.observeCategoryTotals(type, month.atDay(1), month.atEndOfMonth()).map { rows ->
            rows.map { CategorySum(it.categoryId, it.name, it.color, it.emoji, it.total) }
        }

    fun observeMethodSums(type: TransactionType, month: YearMonth): Flow<List<MethodSum>> =
        transactionDao.observeMethodTotals(type, month.atDay(1), month.atEndOfMonth()).map { rows ->
            rows.map { MethodSum(it.paymentMethod, it.total) }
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
        persist(entity)
        learnMerchantRule(entity)
    }

    /** 매월 나눠 기록한 할부의 한 회차를 지우면 묶음 전체를 지운다. */
    suspend fun delete(entity: TransactionEntity) {
        val groupId = entity.installmentGroupId
        if (groupId != null) transactionDao.deleteWithInstallments(groupId) else transactionDao.delete(entity)
    }

    // ---------- 월별 정리 ----------

    suspend fun planMonthClear(month: YearMonth, scope: ClearScope): MonthClearPlan =
        MonthClearPlanner.plan(transactionDao.findAllInRange(month.atDay(1), month.atEndOfMonth()), scope)

    /**
     * [plan] 대로 지우고, 되돌리기에 쓸 지운 내역 전체를 돌려준다 (할부 묶음의 다른 달 회차 포함).
     * 가맹점 → 카테고리 학습 규칙은 기록이 아니라 지우지 않는다. 다시 가져올 때 그대로 쓰인다.
     */
    suspend fun clearMonth(plan: MonthClearPlan): List<TransactionEntity> = db.withTransaction {
        if (plan.isEmpty) return@withTransaction emptyList()
        val removed = (
            plan.rowIds.chunked(SQL_CHUNK).flatMap { transactionDao.findByIds(it) } +
                plan.installmentGroupIds.chunked(SQL_CHUNK).flatMap { transactionDao.findByInstallmentGroups(it) }
            ).distinctBy { it.id }
        removed.map { it.id }.chunked(SQL_CHUNK).forEach { transactionDao.deleteByIds(it) }
        removed
    }

    /** [clearMonth] 되돌리기. 다시 넣은 건수를 돌려준다 (그 사이 다시 들어온 같은 결제는 건너뛴다) */
    suspend fun restore(removed: List<TransactionEntity>): Int = db.withTransaction {
        removed.chunked(SQL_CHUNK).sumOf { chunk -> transactionDao.insertAll(chunk).count { it != -1L } }
    }

    /**
     * 저장. 확정되는 할부 지출이고 "매월 나눠 기록" 설정이면 회차별 내역으로 나눈다.
     * 1회차는 원래 내역(id)을 그대로 쓰고, 그 id 를 묶음 id 로 쓴다.
     */
    private suspend fun persist(entity: TransactionEntity) {
        val months = entity.installmentMonths
        val shouldSplit = months != null && months >= 2 &&
            entity.installmentIndex == null &&
            entity.status == TransactionStatus.CONFIRMED &&
            entity.type == TransactionType.EXPENSE &&
            !entity.isCancellation &&
            settings.splitInstallments.value
        if (!shouldSplit) {
            if (entity.id == 0L) transactionDao.insert(entity) else transactionDao.update(entity)
            return
        }
        db.withTransaction {
            val firstId = if (entity.id == 0L) transactionDao.insert(entity) else entity.id
            InstallmentPlanner.split(entity.amount, months, entity.date).forEach { part ->
                val row = entity.copy(
                    id = if (part.index == 1) firstId else 0,
                    amount = part.amount,
                    date = part.date,
                    installmentIndex = part.index,
                    installmentGroupId = firstId,
                    // 중복 판정 키는 1회차에만 남긴다
                    dedupKey = if (part.index == 1) entity.dedupKey else null,
                    occurredAt = if (part.index == 1) entity.occurredAt else null,
                )
                if (part.index == 1) transactionDao.update(row) else transactionDao.insert(row)
            }
        }
    }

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
            entity.cancelsTransactionId?.let { transactionDao.deleteWithInstallments(it) }
            transactionDao.delete(entity)
            return
        }
        // 해외 결제로 원화 금액이 아직 없으면 확정할 수 없다
        if (entity.amount == 0L) return
        val confirmed = entity.copy(status = TransactionStatus.CONFIRMED)
        persist(confirmed)
        learnMerchantRule(confirmed)
    }

    /** 원화 금액이 없는 해외 결제는 건너뛴다 */
    suspend fun confirmAll(entities: List<TransactionEntity>) = entities.forEach { confirm(it) }

    // ---------- 자동 인식 저장 ----------

    suspend fun existsSimilar(
        type: TransactionType,
        amount: Long,
        isCancellation: Boolean,
        foreignAmount: String?,
        from: Long,
        to: Long,
    ): Boolean = transactionDao.existsSimilar(type, amount, isCancellation, foreignAmount, from, to)

    /**
     * 승인취소의 원거래: 같은 금액·가맹점 → 같은 금액 → 합계가 같은 할부 묶음(의 1회차) 순으로 찾는다.
     */
    suspend fun findCancelTarget(amount: Long, merchant: String?, since: LocalDate): TransactionEntity? =
        transactionDao.findCancelTarget(amount, merchant, since)
            ?: merchant?.let { transactionDao.findCancelTarget(amount, null, since) }
            ?: transactionDao.findInstallmentGroupByTotal(amount, since)?.let { transactionDao.findEntityById(it) }

    /** @return 새 id, dedupKey 가 겹쳐 무시되면 -1 */
    suspend fun insertCaptured(entity: TransactionEntity): Long = transactionDao.insertIgnore(entity)

    /** [id] 가 "기타"(아무 규칙에도 안 걸렸을 때 가는 곳)인지 */
    suspend fun isFallbackCategory(id: Long, type: TransactionType): Boolean =
        categoryDao.findIdByName(CategoryGuesser.fallback(type), type) == id

    /** AI 에게 고르게 할 카테고리 이름들 ("기타"는 고를 이유가 없어 뺀다) */
    suspend fun categoryNamesForSuggestion(type: TransactionType): List<String> =
        categoryDao.observeByType(type).first().map { it.name }.filter { it != CategoryGuesser.fallback(type) }

    suspend fun findCategoryIdByName(name: String, type: TransactionType): Long? = categoryDao.findIdByName(name, type)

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
        if (entity.source == TransactionSource.MANUAL || entity.status != TransactionStatus.CONFIRMED) return
        merchantRuleDao.upsert(MerchantCategoryRule(merchant = merchant, categoryId = entity.categoryId))
    }

    private companion object {
        /** SQLite 변수 개수 제한을 넘지 않게 나눠 처리한다 */
        const val SQL_CHUNK = 500
    }
}
