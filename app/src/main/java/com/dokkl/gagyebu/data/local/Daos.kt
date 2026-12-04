package com.dokkl.gagyebu.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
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
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun findById(id: Long): TransactionWithCategory?

    @Query(
        """
        SELECT type, SUM(amount) AS total FROM transactions
        WHERE status = 'CONFIRMED' AND date BETWEEN :start AND :end
        GROUP BY type
        """
    )
    fun observeTypeTotals(start: LocalDate, end: LocalDate): Flow<List<TypeTotal>>

    @Query(
        """
        SELECT c.id AS categoryId, c.name AS name, c.color AS color, SUM(t.amount) AS total
        FROM transactions t JOIN categories c ON t.categoryId = c.id
        WHERE t.status = 'CONFIRMED' AND t.type = :type AND t.date BETWEEN :start AND :end
        GROUP BY c.id
        ORDER BY total DESC
        """
    )
    fun observeCategoryTotals(type: TransactionType, start: LocalDate, end: LocalDate): Flow<List<CategoryTotalRow>>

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

    @Insert
    suspend fun insert(entity: TransactionEntity): Long

    @Update
    suspend fun update(entity: TransactionEntity)

    @Delete
    suspend fun delete(entity: TransactionEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE type = :type ORDER BY sortOrder, id")
    fun observeByType(type: TransactionType): Flow<List<CategoryEntity>>

    @Insert
    suspend fun insert(entity: CategoryEntity): Long
}
