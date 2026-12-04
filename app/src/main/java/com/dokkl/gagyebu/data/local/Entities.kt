package com.dokkl.gagyebu.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.dokkl.gagyebu.domain.TransactionSource
import com.dokkl.gagyebu.domain.TransactionStatus
import com.dokkl.gagyebu.domain.TransactionType
import java.time.LocalDate

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: TransactionType,
    /** ARGB, 예: 0xFFE57373 */
    val color: Long,
    val sortOrder: Int = 0,
    val isDefault: Boolean = false,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            // 거래가 참조 중인 카테고리는 삭제할 수 없다
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("date"),
        Index("categoryId"),
        // 자동 인식 중복 방지용. NULL(수동 입력)은 여러 개 허용된다.
        Index(value = ["dedupKey"], unique = true),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    /** 원 단위 정수. 부동소수점 금지. */
    val amount: Long,
    val categoryId: Long,
    val date: LocalDate,
    val merchant: String? = null,
    val memo: String? = null,
    val source: TransactionSource = TransactionSource.MANUAL,
    val status: TransactionStatus = TransactionStatus.CONFIRMED,
    /** 자동 인식 원문 (디버깅/재파싱용) */
    val rawText: String? = null,
    val dedupKey: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class TransactionWithCategory(
    @Embedded val transaction: TransactionEntity,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val category: CategoryEntity,
)

/** DAO 집계 결과 */
data class TypeTotal(val type: TransactionType, val total: Long)

data class CategoryTotalRow(val categoryId: Long, val name: String, val color: Long, val total: Long)

data class MonthTotalRow(val yearMonth: String, val total: Long)
