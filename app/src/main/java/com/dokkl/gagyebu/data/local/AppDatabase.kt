package com.dokkl.gagyebu.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dokkl.gagyebu.domain.TransactionType

@Database(
    entities = [CategoryEntity::class, TransactionEntity::class, MerchantCategoryRule::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        // v2: 자동 인식 컬럼(occurredAt, institution, isCancellation, cancelsTransactionId) + 가맹점 규칙 테이블
        AutoMigration(from = 1, to = 2),
        // v3: 해외 결제(foreignCurrency, foreignAmount), 할부(installmentMonths, installmentIndex, installmentGroupId)
        AutoMigration(from = 2, to = 3),
        // v4: 결제수단(paymentMethod)
        AutoMigration(from = 3, to = 4),
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantRuleDao(): MerchantRuleDao

    companion object {
        const val NAME = "gagyebu.db"

        /** DB 최초 생성 시 기본 카테고리를 넣는다. */
        val SEED_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                DefaultCategories.all.forEachIndexed { index, c ->
                    db.execSQL(
                        "INSERT INTO categories (name, type, color, sortOrder, isDefault) VALUES (?, ?, ?, ?, 1)",
                        arrayOf<Any>(c.name, c.type.name, c.color, index),
                    )
                }
            }
        }
    }
}

object DefaultCategories {
    data class Seed(val name: String, val type: TransactionType, val color: Long)

    val all = listOf(
        Seed("식비", TransactionType.EXPENSE, 0xFFE57373),
        Seed("카페·간식", TransactionType.EXPENSE, 0xFFA1887F),
        Seed("교통", TransactionType.EXPENSE, 0xFF64B5F6),
        Seed("주거·통신", TransactionType.EXPENSE, 0xFF9575CD),
        Seed("생활·마트", TransactionType.EXPENSE, 0xFF4DB6AC),
        Seed("쇼핑", TransactionType.EXPENSE, 0xFFF06292),
        Seed("의료·건강", TransactionType.EXPENSE, 0xFF81C784),
        Seed("문화·여가", TransactionType.EXPENSE, 0xFFFFB74D),
        Seed("교육", TransactionType.EXPENSE, 0xFF7986CB),
        Seed("경조사·선물", TransactionType.EXPENSE, 0xFFFF8A65),
        Seed("기타 지출", TransactionType.EXPENSE, 0xFF90A4AE),
        Seed("급여", TransactionType.INCOME, 0xFF43A047),
        Seed("부수입", TransactionType.INCOME, 0xFF26A69A),
        Seed("용돈", TransactionType.INCOME, 0xFF5C6BC0),
        Seed("기타 수입", TransactionType.INCOME, 0xFF78909C),
    )
}
