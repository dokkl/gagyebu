package com.dokkl.gagyebu.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dokkl.gagyebu.data.local.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 이미 설치된 앱의 DB 가 새 버전으로 올라갈 때 데이터가 맞게 바뀌는지 (Flyway 마이그레이션 검증과 같은 역할) */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun `v4 에서 v7 으로 - 육아 추가, 이모지 채움, 파스텔 색`() {
        helper.createDatabase(DB, 4).use { db ->
            // 식비는 예전 기본 색, 강아지는 사용자가 고른 표에 없는 색(그대로 남아야 함)
            db.execSQL("INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES ('식비', 'EXPENSE', ${0xFFE57373}, 0, 1)")
            db.execSQL("INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES ('교육', 'EXPENSE', 1, 8, 1)")
            db.execSQL("INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES ('강아지', 'EXPENSE', 1, 9, 0)")
            db.execSQL("INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES ('비상금', 'INCOME', 1, 9, 0)")
        }
        val db = helper.runMigrationsAndValidate(
            DB, 7, true, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7,
        )
        val emojis = db.query("SELECT name, emoji FROM categories").use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) }
        }
        assertEquals(mapOf("식비" to "🍚", "교육" to "📚", "강아지" to "🐶", "비상금" to "🏷️", "육아" to "👶"), emojis)

        val colors = db.query("SELECT name, color FROM categories").use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), c.getLong(1)) }
        }
        assertEquals(0xFFF4A09C, colors["식비"])   // 예전 기본 색 → 파스텔
        assertEquals(0xFFD4A5E0, colors["육아"])   // v5 에서 예전 색으로 들어온 육아도 파스텔로
        assertEquals(1L, colors["강아지"])         // 표에 없는 색은 그대로
    }

    @Test
    fun `v7 에서 v8 으로 - aiAssist 열 추가, 기존 내역 유지`() {
        helper.createDatabase(DB, 7).use { db ->
            db.execSQL("INSERT INTO categories (id, name, type, color, sortOrder, isDefault, emoji) VALUES (1, '식비', 'EXPENSE', 1, 0, 1, '🍚')")
            db.execSQL(
                "INSERT INTO transactions (type, amount, categoryId, date, source, status, createdAt, isCancellation) " +
                    "VALUES ('EXPENSE', 12500, 1, 20000, 'MANUAL', 'CONFIRMED', 1, 0)",
            )
        }
        val db = helper.runMigrationsAndValidate(DB, 8, true)
        db.query("SELECT amount, aiAssist FROM transactions").use { c ->
            assertEquals(true, c.moveToFirst())
            assertEquals(12_500L, c.getLong(0))
            assertEquals(true, c.isNull(1))
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
