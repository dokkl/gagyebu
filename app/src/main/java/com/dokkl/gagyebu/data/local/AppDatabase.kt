package com.dokkl.gagyebu.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dokkl.gagyebu.domain.CategoryEmoji
import com.dokkl.gagyebu.domain.CategoryRules
import com.dokkl.gagyebu.domain.TransactionType

@Database(
    entities = [CategoryEntity::class, TransactionEntity::class, MerchantCategoryRule::class],
    version = 8,
    exportSchema = true,
    autoMigrations = [
        // v2: 자동 인식 컬럼(occurredAt, institution, isCancellation, cancelsTransactionId) + 가맹점 규칙 테이블
        AutoMigration(from = 1, to = 2),
        // v3: 해외 결제(foreignCurrency, foreignAmount), 할부(installmentMonths, installmentIndex, installmentGroupId)
        AutoMigration(from = 2, to = 3),
        // v4: 결제수단(paymentMethod)
        AutoMigration(from = 3, to = 4),
        // v5: 스키마 변경 없음. 기본 카테고리 '육아' 추가는 데이터 변경이라
        //     수동 마이그레이션(MIGRATION_4_5, DatabaseModule 에서 등록)으로 한다.
        // v6: 카테고리 이모지(emoji). 기존 카테고리에 이모지를 채워야 해서 수동(MIGRATION_5_6)
        // v7: 스키마 변경 없음. 카테고리 색을 파스텔로 바꾸는 데이터 변경(MIGRATION_6_7)
        // v8: 기기 안 AI 도움 표시(aiAssist)
        AutoMigration(from = 7, to = 8),
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantRuleDao(): MerchantRuleDao

    companion object {
        const val NAME = "gagyebu.db"

        /**
         * 이미 설치된 앱에 기본 카테고리 '육아'를 추가한다. (새로 설치하면 SEED_CALLBACK 이 넣는다)
         * sortOrder 를 '교육'과 같게 두면 정렬(sortOrder, id)에서 교육 바로 뒤에 온다.
         * 같은 이름이 이미 있으면(사용자가 직접 만든 경우 등) 넣지 않는다.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(INSERT_PARENTING_CATEGORY_SQL)
            }
        }

        /**
         * 카테고리에 emoji 컬럼을 추가하고, 기존 카테고리에 이모지를 채운다.
         * 기본 카테고리는 정해진 이모지, 사용자가 만든 카테고리는 이름으로 추천한 이모지.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN emoji TEXT NOT NULL DEFAULT ''")
                val rows = db.query("SELECT id, name, type, isDefault FROM categories").use { c ->
                    buildList {
                        while (c.moveToNext()) add(listOf(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3)))
                    }
                }
                rows.forEach { (id, name, type, isDefault) ->
                    val emoji = DefaultCategories.emojiFor(name as String, type as String)
                        .takeIf { isDefault == 1 }
                        ?: CategoryEmoji.suggest(name)
                    db.execSQL("UPDATE categories SET emoji = ? WHERE id = ?", arrayOf<Any>(emoji, id as Long))
                }
            }
        }

        /**
         * 예전 진한 색을 쓰는 카테고리를 같은 계열 파스텔 색으로 바꾼다.
         * 사용자가 예전 선택지에서 고른 색도 함께 바뀌고, 표에 없는 색은 그대로 둔다.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                CategoryRules.LEGACY_TO_PASTEL.forEach { (legacy, pastel) ->
                    db.execSQL("UPDATE categories SET color = ? WHERE color = ?", arrayOf<Any>(pastel, legacy))
                }
            }
        }

        const val INSERT_PARENTING_CATEGORY_SQL = """
            INSERT INTO categories (name, type, color, sortOrder, isDefault)
            SELECT '육아', 'EXPENSE', 4290406600, -- 0xFFBA68C8 (예전 색, v7 에서 파스텔로 바뀐다)
                   COALESCE((SELECT sortOrder FROM categories WHERE name = '교육' AND type = 'EXPENSE'), 99), 1
            WHERE NOT EXISTS (SELECT 1 FROM categories WHERE name = '육아' AND type = 'EXPENSE')
        """

        /** DB 최초 생성 시 기본 카테고리를 넣는다. */
        val SEED_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                DefaultCategories.all.forEachIndexed { index, c ->
                    db.execSQL(
                        "INSERT INTO categories (name, type, color, sortOrder, isDefault, emoji) VALUES (?, ?, ?, ?, 1, ?)",
                        arrayOf<Any>(c.name, c.type.name, c.color, index, c.emoji),
                    )
                }
            }
        }
    }
}

object DefaultCategories {
    data class Seed(val name: String, val type: TransactionType, val color: Long, val emoji: String)

    val all = listOf(
        Seed("식비", TransactionType.EXPENSE, 0xFFF4A09C, "🍚"),
        Seed("카페·간식", TransactionType.EXPENSE, 0xFFC8AFA4, "☕"),
        Seed("교통", TransactionType.EXPENSE, 0xFF9CCBF5, "🚌"),
        Seed("주거·통신", TransactionType.EXPENSE, 0xFFB9A7E6, "🏠"),
        Seed("생활·마트", TransactionType.EXPENSE, 0xFF8ED7C3, "🛒"),
        Seed("쇼핑", TransactionType.EXPENSE, 0xFFF7A8C4, "🛍️"),
        Seed("의료·건강", TransactionType.EXPENSE, 0xFFA8DBA8, "💊"),
        Seed("문화·여가", TransactionType.EXPENSE, 0xFFFFC98B, "🎬"),
        Seed("교육", TransactionType.EXPENSE, 0xFFA5B4EC, "📚"),
        Seed("육아", TransactionType.EXPENSE, 0xFFD4A5E0, "👶"),
        Seed("경조사·선물", TransactionType.EXPENSE, 0xFFFFAE94, "🎁"),
        Seed("기타 지출", TransactionType.EXPENSE, 0xFFB4C3CB, "💸"),
        Seed("급여", TransactionType.INCOME, 0xFFA8DBA8, "💰"),
        Seed("부수입", TransactionType.INCOME, 0xFF8ED7C3, "💵"),
        Seed("용돈", TransactionType.INCOME, 0xFFA5B4EC, "🐷"),
        Seed("기타 수입", TransactionType.INCOME, 0xFFA3B1BA, "✨"),
    )

    fun emojiFor(name: String, type: String): String? =
        all.firstOrNull { it.name == name && it.type.name == type }?.emoji
}
