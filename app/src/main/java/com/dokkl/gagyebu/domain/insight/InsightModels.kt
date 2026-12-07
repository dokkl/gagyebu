package com.dokkl.gagyebu.domain.insight

import java.time.LocalDate

/**
 * 분석에 쓰는 지출 한 건. Room 엔티티와 떼어 두어 순수 JVM 테스트로 검증한다.
 * 확정된 지출만 넣는다 (취소, 할부 회차는 [InsightTx.from] 쪽에서 거른다).
 */
data class InsightTx(
    val id: Long,
    val date: LocalDate,
    val amount: Long,
    val merchant: String?,
    val categoryId: Long,
    val categoryName: String,
    val categoryEmoji: String,
    /** 결제 시각 (자동 인식). 직접 입력은 null */
    val occurredAt: Long?,
    /** 기록한 시각. 직접 입력 중복 판단에 쓴다 */
    val createdAt: Long,
    /** 할부 결제인지. 할부 회차는 매달 나와도 구독이 아니다 */
    val isInstallment: Boolean = false,
)

/** 가맹점 이름 비교용: 공백·괄호·대소문자 차이를 무시한다. "(주)스타벅스 강남" == "스타벅스강남" */
internal fun normalizeMerchant(name: String?): String? =
    name?.replace(Regex("""\(주\)|㈜|주식회사"""), "")
        ?.replace(Regex("""[\s()\[\]_.\-]"""), "")
        ?.lowercase()
        ?.ifEmpty { null }

/** 매달 나가는 돈 */
data class RecurringExpense(
    val merchant: String,
    val categoryEmoji: String,
    /** 최근 금액 */
    val amount: Long,
    /** 보통 결제되는 날 (1~31) */
    val dayOfMonth: Int,
    /** 몇 달 연속 나갔는지 */
    val months: Int,
    val lastDate: LocalDate,
    val nextDate: LocalDate,
)

/** 두 번 결제됐을 수도 있는 한 쌍 */
data class DuplicateSuspect(val first: InsightTx, val second: InsightTx) {
    /** "괜찮아요"를 눌러 숨길 때 쓰는 키. 순서와 상관없이 같다. */
    val key: String get() = listOf(first.id, second.id).sorted().joinToString("-")
}

/** 저금이 리포트 */
data class MonthlyReport(
    val headline: String,
    val lines: List<String>,
    /** 지난 기간보다 덜 썼으면 true, 더 썼으면 false, 비교 불가면 null */
    val spentLess: Boolean?,
)
