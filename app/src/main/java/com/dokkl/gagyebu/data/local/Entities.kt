package com.dokkl.gagyebu.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.dokkl.gagyebu.domain.PaymentMethod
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
    /** 목록·통계에 표시할 이모지. 빈 문자열이면 색 점으로 표시한다. (v6) */
    @ColumnInfo(defaultValue = "")
    val emoji: String = "",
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
        Index("occurredAt"),
        Index("installmentGroupId"),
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
    /** 결제 시각 (epoch millis). 자동 인식 중복 판정(±3분)에 쓴다. 수동 입력은 null. */
    val occurredAt: Long? = null,
    /** 알림을 보낸 금융기관 (예: 신한카드) */
    val institution: String? = null,
    /** 승인취소 알림으로 들어온 내역인지 */
    @ColumnInfo(defaultValue = "0")
    val isCancellation: Boolean = false,
    /** 승인취소가 가리키는 원거래 id. 확정하면 원거래와 함께 삭제된다. */
    val cancelsTransactionId: Long? = null,
    /** 해외 결제 통화 (예: USD). 원화가 정해지지 않았으면 amount = 0 이고 확정 전에 입력해야 한다. */
    val foreignCurrency: String? = null,
    /** 외화 금액 문자열 (예: "12.99"). 표시용이라 BigDecimal.toPlainString() 으로 저장한다. */
    val foreignAmount: String? = null,
    /** 할부 개월 수. 일시불은 null */
    val installmentMonths: Int? = null,
    /** 매월 나눠 기록한 경우 몇 회차인지 (1부터). 전액 기록이면 null */
    val installmentIndex: Int? = null,
    /** 나눠 기록한 할부 묶음 id (= 1회차 내역의 id) */
    val installmentGroupId: Long? = null,
    /** 결제수단. 판별할 수 없거나 지정하지 않았으면 null */
    val paymentMethod: PaymentMethod? = null,
    /**
     * 기기 안 AI 가 도운 내역 (v8). 확인 대기함에서 표시해 사용자가 꼭 확인하게 한다.
     * "CATEGORY": 카테고리를 AI 가 추천 / "PARSED": 알림 자체를 AI 가 읽음 / null: AI 도움 없음
     */
    val aiAssist: String? = null,
)

/** 사용자가 확정·수정한 "가맹점 → 카테고리"를 기억해 다음 자동 인식에 쓴다. */
@Entity(
    tableName = "merchant_category_rules",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("categoryId")],
)
data class MerchantCategoryRule(
    @PrimaryKey val merchant: String,
    val categoryId: Long,
    val updatedAt: Long = System.currentTimeMillis(),
)

data class TransactionWithCategory(
    @Embedded val transaction: TransactionEntity,
    @Relation(parentColumn = "categoryId", entityColumn = "id")
    val category: CategoryEntity,
)

/** DAO 집계 결과 */
data class CategoryTotalRow(val categoryId: Long, val name: String, val color: Long, val emoji: String, val total: Long)

data class MonthTotalRow(val yearMonth: String, val total: Long)

/** 카테고리별 내역 수 (확인 대기 포함) */
data class CategoryUsage(val categoryId: Long, val count: Int)

data class MethodTotalRow(val paymentMethod: PaymentMethod?, val total: Long)
