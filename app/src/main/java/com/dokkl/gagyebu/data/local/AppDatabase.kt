package com.dokkl.gagyebu.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dokkl.gagyebu.domain.CategoryEmoji
import com.dokkl.gagyebu.domain.TransactionType

@Database(
    entities = [CategoryEntity::class, TransactionEntity::class, MerchantCategoryRule::class],
    version = 6,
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

        const val INSERT_PARENTING_CATEGORY_SQL = """
            INSERT INTO categories (name, type, color, sortOrder, isDefault)
            SELECT '육아', 'EXPENSE', 4290406600,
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
        Seed("식비", TransactionType.EXPENSE, 0xFFE57373, "🍚"),
        Seed("카페·간식", TransactionType.EXPENSE, 0xFFA1887F, "☕"),
        Seed("교통", TransactionType.EXPENSE, 0xFF64B5F6, "🚌"),
        Seed("주거·통신", TransactionType.EXPENSE, 0xFF9575CD, "🏠"),
        Seed("생활·마트", TransactionType.EXPENSE, 0xFF4DB6AC, "🛒"),
        Seed("쇼핑", TransactionType.EXPENSE, 0xFFF06292, "🛍️"),
        Seed("의료·건강", TransactionType.EXPENSE, 0xFF81C784, "💊"),
        Seed("문화·여가", TransactionType.EXPENSE, 0xFFFFB74D, "🎬"),
        Seed("교육", TransactionType.EXPENSE, 0xFF7986CB, "📚"),
        Seed("육아", TransactionType.EXPENSE, 0xFFBA68C8, "👶"),
        Seed("경조사·선물", TransactionType.EXPENSE, 0xFFFF8A65, "🎁"),
        Seed("기타 지출", TransactionType.EXPENSE, 0xFF90A4AE, "💸"),
        Seed("급여", TransactionType.INCOME, 0xFF43A047, "💰"),
        Seed("부수입", TransactionType.INCOME, 0xFF26A69A, "💵"),
        Seed("용돈", TransactionType.INCOME, 0xFF5C6BC0, "🐷"),
        Seed("기타 수입", TransactionType.INCOME, 0xFF78909C, "✨"),
    )

    fun emojiFor(name: String, type: String): String? =
        all.firstOrNull { it.name == name && it.type.name == type }?.emoji
}
