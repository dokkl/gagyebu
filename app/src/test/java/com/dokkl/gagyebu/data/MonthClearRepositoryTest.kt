package com.dokkl.gagyebu.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dokkl.gagyebu.capture.AppSettings
import com.dokkl.gagyebu.data.local.AppDatabase
import com.dokkl.gagyebu.data.local.CategoryEntity
import com.dokkl.gagyebu.data.local.TransactionEntity
import com.dokkl.gagyebu.data.repository.ClearScope
import com.dokkl.gagyebu.data.repository.LedgerRepository
import com.dokkl.gagyebu.domain.TransactionSource
import com.dokkl.gagyebu.domain.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

// 코루틴 테스트는 메서드 이름이 클래스 파일 이름이 되므로 영문 이름을 쓴다
/** 한 달 정리 → 되돌리기가 할부 묶음(다른 달 회차)까지 원래대로 돌아오는지 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonthClearRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: LedgerRepository
    private val dec = YearMonth.of(2026, 12)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = LedgerRepository(db.transactionDao(), db.categoryDao(), db.merchantRuleDao(), db, AppSettings(context))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun insert(id: Long, date: LocalDate, source: TransactionSource, groupId: Long? = null, index: Int? = null) =
        db.transactionDao().insert(
            TransactionEntity(
                id = id, type = TransactionType.EXPENSE, amount = 10_000, categoryId = 1, date = date,
                source = source, installmentGroupId = groupId, installmentIndex = index,
                dedupKey = "key-$id",
            ),
        )

    @Test
    fun clearThenRestoreKeepsEverythingElse() = runBlocking {
        db.categoryDao().insert(CategoryEntity(id = 1, name = "기타 지출", type = TransactionType.EXPENSE, color = 0))
        insert(1, LocalDate.of(2026, 12, 3), TransactionSource.NOTIFICATION)
        insert(2, LocalDate.of(2026, 12, 4), TransactionSource.MANUAL)
        // 12월에 산 3개월 할부: 12월·1월·2월 회차
        insert(3, LocalDate.of(2026, 12, 5), TransactionSource.NOTIFICATION, groupId = 3, index = 1)
        insert(4, LocalDate.of(2027, 1, 5), TransactionSource.NOTIFICATION, groupId = 3, index = 2)
        insert(5, LocalDate.of(2027, 2, 5), TransactionSource.NOTIFICATION, groupId = 3, index = 3)
        // 11월에 산 할부의 12월 회차
        insert(6, LocalDate.of(2026, 11, 20), TransactionSource.IMPORT, groupId = 6, index = 1)
        insert(7, LocalDate.of(2026, 12, 20), TransactionSource.IMPORT, groupId = 6, index = 2)
        // 다른 달 자동 기록
        insert(8, LocalDate.of(2026, 11, 1), TransactionSource.NOTIFICATION)

        val plan = repo.planMonthClear(dec, ClearScope.AUTO_ONLY)
        assertEquals(2, plan.count)
        val removed = repo.clearMonth(plan)

        assertEquals(listOf(1L, 3L, 4L, 5L), removed.map { it.id }.sorted())
        assertEquals(listOf(2L, 6L, 7L, 8L), remainingIds())

        repo.restore(removed)
        assertEquals((1L..8L).toList(), remainingIds())
        assertEquals("key-3", db.transactionDao().findEntityById(3)?.dedupKey)
    }

    private suspend fun remainingIds(): List<Long> =
        db.transactionDao().findAllInRange(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31)).map { it.id }.sorted()
}
