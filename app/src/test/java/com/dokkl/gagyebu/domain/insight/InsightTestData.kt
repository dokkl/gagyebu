package com.dokkl.gagyebu.domain.insight

import java.time.LocalDate
import java.time.ZoneId

private var nextId = 1L

internal fun tx(
    date: LocalDate,
    amount: Long,
    merchant: String? = null,
    category: Pair<Long, String> = 1L to "식비",
    emoji: String = "🍚",
    at: String? = null,
    createdAt: Long = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    installment: Boolean = false,
) = InsightTx(
    id = nextId++,
    date = date,
    amount = amount,
    merchant = merchant,
    categoryId = category.first,
    categoryName = category.second,
    categoryEmoji = emoji,
    occurredAt = at?.let { date.atTime(java.time.LocalTime.parse(it)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() },
    createdAt = createdAt,
    isInstallment = installment,
)

internal fun d(s: String): LocalDate = LocalDate.parse(s)
