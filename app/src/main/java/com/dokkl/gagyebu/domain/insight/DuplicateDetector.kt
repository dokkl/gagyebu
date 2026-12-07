package com.dokkl.gagyebu.domain.insight

/**
 * 같은 곳에서 같은 금액이 짧은 시간 안에 두 번 기록된 내역을 찾는다.
 * - 자동 인식: 결제 시각이 [PAYMENT_WINDOW_MS] 안
 *   (3분 안은 자동 인식 단계에서 이미 같은 결제로 합쳐지므로, 여기서는 그보다 긴 간격이 주로 걸린다)
 * - 직접 입력: 같은 날, 기록 시각이 [MANUAL_WINDOW_MS] 안 (저장 버튼을 두 번 누른 경우)
 */
object DuplicateDetector {
    const val PAYMENT_WINDOW_MS = 30 * 60 * 1000L
    const val MANUAL_WINDOW_MS = 5 * 60 * 1000L

    fun detect(txs: List<InsightTx>, dismissed: Set<String> = emptySet()): List<DuplicateSuspect> {
        val result = mutableListOf<DuplicateSuspect>()
        txs.filter { it.amount > 0 && !it.isInstallment }
            .groupBy { Triple(normalizeMerchant(it.merchant), it.amount, it.occurredAt != null) }
            .filterKeys { it.first != null }
            .forEach { (key, group) ->
                val auto = key.third
                val sorted = group.sortedBy { if (auto) it.occurredAt!! else it.createdAt }
                sorted.zipWithNext().forEach { (a, b) ->
                    val close = if (auto) {
                        b.occurredAt!! - a.occurredAt!! <= PAYMENT_WINDOW_MS
                    } else {
                        a.date == b.date && b.createdAt - a.createdAt <= MANUAL_WINDOW_MS
                    }
                    if (close) result += DuplicateSuspect(a, b)
                }
            }
        return result.filter { it.key !in dismissed }.sortedByDescending { it.second.date }
    }
}
