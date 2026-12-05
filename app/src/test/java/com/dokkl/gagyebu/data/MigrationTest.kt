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
@Config(sdk = [35])
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun `v4 에서 v6 으로 - 육아 추가, 기본·사용자 카테고리에 이모지`() {
        helper.createDatabase(DB, 4).use { db ->
            db.execSQL("INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES ('식비', 'EXPENSE', 1, 0, 1)")
            db.execSQL("INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES ('교육', 'EXPENSE', 1, 8, 1)")
            db.execSQL("INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES ('강아지', 'EXPENSE', 1, 9, 0)")
            db.execSQL("INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES ('비상금', 'INCOME', 1, 9, 0)")
        }
        val db = helper.runMigrationsAndValidate(DB, 6, true, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
        val emojis = db.query("SELECT name, emoji FROM categories").use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) }
        }
        assertEquals(mapOf("식비" to "🍚", "교육" to "📚", "강아지" to "🐶", "비상금" to "🏷️", "육아" to "👶"), emojis)
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
