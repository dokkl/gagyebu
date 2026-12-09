package com.dokkl.gagyebu.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.dokkl.gagyebu.domain.TransactionType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TransactionDao {

    @Transaction
    @Query(
        """
        SELECT * FROM transactions
        WHERE status = 'CONFIRMED' AND date BETWEEN :start AND :end
        ORDER BY date DESC, createdAt DESC
        """
    )
    fun observeConfirmed(start: LocalDate, end: LocalDate): Flow<List<TransactionWithCategory>>

    @Transaction
    @Query(
        """
        SELECT * FROM transactions
        WHERE status = 'CONFIRMED' AND categoryId = :categoryId AND date BETWEEN :start AND :end
        ORDER BY date DESC, createdAt DESC
        """
    )
    fun observeConfirmedByCategory(categoryId: Long, start: LocalDate, end: LocalDate): Flow<List<TransactionWithCategory>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun findById(id: Long): TransactionWithCategory?


    @Query(
        """
        SELECT c.id AS categoryId, c.name AS name, c.color AS color, c.emoji AS emoji, SUM(t.amount) AS total
        FROM transactions t JOIN categories c ON t.categoryId = c.id
        WHERE t.status = 'CONFIRMED' AND t.type = :type AND t.date BETWEEN :start AND :end
        GROUP BY c.id
        ORDER BY total DESC
        """
    )
    fun observeCategoryTotals(type: TransactionType, start: LocalDate, end: LocalDate): Flow<List<CategoryTotalRow>>

    @Query(
        """
        SELECT paymentMethod, SUM(amount) AS total FROM transactions
        WHERE status = 'CONFIRMED' AND type = :type AND date BETWEEN :start AND :end
        GROUP BY paymentMethod
        ORDER BY total DESC
        """
    )
    fun observeMethodTotals(type: TransactionType, start: LocalDate, end: LocalDate): Flow<List<MethodTotalRow>>

    /** date 는 epochDay 로 저장되어 있으므로 초 단위로 바꿔 월(YYYY-MM)로 묶는다. */
    @Query(
        """
        SELECT strftime('%Y-%m', date * 86400, 'unixepoch') AS yearMonth, SUM(amount) AS total
        FROM transactions
        WHERE status = 'CONFIRMED' AND type = :type AND date BETWEEN :start AND :end
        GROUP BY yearMonth
        ORDER BY yearMonth
        """
    )
    fun observeMonthTotals(type: TransactionType, start: LocalDate, end: LocalDate): Flow<List<MonthTotalRow>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE status = 'PENDING' ORDER BY COALESCE(occurredAt, createdAt) DESC")
    fun observePending(): Flow<List<TransactionWithCategory>>

    @Query("SELECT COUNT(*) FROM transactions WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    /** 같은 결제가 다른 경로(문자·앱 푸시·알림톡)로 이미 들어왔는지 */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM transactions
            WHERE type = :type AND amount = :amount AND isCancellation = :isCancellation
              AND foreignAmount IS :foreignAmount
              AND occurredAt BETWEEN :from AND :to
        )
        """
    )
    suspend fun existsSimilar(
        type: TransactionType,
        amount: Long,
        isCancellation: Boolean,
        foreignAmount: String?,
        from: Long,
        to: Long,
    ): Boolean

    /** 승인취소의 원거래 후보. merchant 가 null 이면 가맹점 조건 없이 찾는다. */
    @Query(
        """
        SELECT * FROM transactions
        WHERE type = 'EXPENSE' AND isCancellation = 0 AND amount = :amount
          AND installmentIndex IS NULL
          AND (:merchant IS NULL OR merchant = :merchant)
          AND date >= :since
        ORDER BY date DESC, createdAt DESC
        LIMIT 1
        """
    )
    suspend fun findCancelTarget(amount: Long, merchant: String?, since: LocalDate): TransactionEntity?

    @Insert
    suspend fun insert(entity: TransactionEntity): Long

    /** dedupKey 가 겹치면 무시하고 -1 을 돌려준다 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: TransactionEntity): Long

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 그 기간 날짜의 모든 내역 (확인 대기 포함). 월별 정리에 쓴다 */
    @Query("SELECT * FROM transactions WHERE date BETWEEN :start AND :end")
    suspend fun findAllInRange(start: LocalDate, end: LocalDate): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id IN (:ids)")
    suspend fun findByIds(ids: List<Long>): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE installmentGroupId IN (:groupIds)")
    suspend fun findByInstallmentGroups(groupIds: List<Long>): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /**
     * 되돌리기: 지운 내역을 원래 id 그대로 다시 넣는다.
     * 그 사이 같은 결제가 다시 들어왔으면(같은 중복 판정 키) 그 건은 건너뛴다.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<TransactionEntity>): List<Long>

    /** 카테고리를 지우기 전에 내역을 다른 카테고리로 옮긴다 */
    @Query("UPDATE transactions SET categoryId = :to WHERE categoryId = :from")
    suspend fun reassignCategory(from: Long, to: Long)

    /** 내역 하나, 또는 그 내역이 1회차인 할부 묶음 전체를 지운다 */
    @Query("DELETE FROM transactions WHERE id = :id OR installmentGroupId = :id")
    suspend fun deleteWithInstallments(id: Long)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun findEntityById(id: Long): TransactionEntity?

    /** 승인취소 금액과 합계가 같은, 매월 나눠 기록한 할부 묶음 */
    @Query(
        """
        SELECT installmentGroupId FROM transactions
        WHERE installmentGroupId IS NOT NULL
        GROUP BY installmentGroupId
        HAVING SUM(amount) = :amount AND MIN(date) >= :since
        ORDER BY installmentGroupId DESC
        LIMIT 1
        """
    )
    suspend fun findInstallmentGroupByTotal(amount: Long, since: LocalDate): Long?

    @Update
    suspend fun update(entity: TransactionEntity)

    @Delete
    suspend fun delete(entity: TransactionEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE type = :type ORDER BY sortOrder, id")
    fun observeByType(type: TransactionType): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun findById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE id = :id")
    fun observeById(id: Long): Flow<CategoryEntity?>

    @Query("SELECT id FROM categories WHERE name = :name AND type = :type LIMIT 1")
    suspend fun findIdByName(name: String, type: TransactionType): Long?

    @Query("SELECT id FROM categories WHERE type = :type ORDER BY sortOrder, id LIMIT 1")
    suspend fun firstIdByType(type: TransactionType): Long?

    @Query("SELECT categoryId, COUNT(*) AS count FROM transactions GROUP BY categoryId")
    fun observeUsageCounts(): Flow<List<CategoryUsage>>

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :id")
    suspend fun usageCount(id: Long): Int

    @Query("SELECT MAX(sortOrder) FROM categories WHERE type = :type")
    suspend fun maxSortOrder(type: TransactionType): Int?

    @Query("UPDATE categories SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Insert
    suspend fun insert(entity: CategoryEntity): Long

    @Update
    suspend fun update(entity: CategoryEntity)

    @Delete
    suspend fun delete(entity: CategoryEntity)
}

@Dao
interface MerchantRuleDao {
    @Query("SELECT categoryId FROM merchant_category_rules WHERE merchant = :merchant")
    suspend fun findCategoryId(merchant: String): Long?

    @Upsert
    suspend fun upsert(rule: MerchantCategoryRule)

    @Query("UPDATE merchant_category_rules SET categoryId = :to WHERE categoryId = :from")
    suspend fun reassignCategory(from: Long, to: Long)
}
