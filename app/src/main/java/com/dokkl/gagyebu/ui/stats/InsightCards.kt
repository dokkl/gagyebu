package com.dokkl.gagyebu.ui.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dokkl.gagyebu.domain.insight.DuplicateSuspect
import com.dokkl.gagyebu.domain.insight.InsightTx
import com.dokkl.gagyebu.domain.insight.MonthlyReport
import com.dokkl.gagyebu.domain.insight.RecurringExpense
import com.dokkl.gagyebu.ui.components.Mascot
import com.dokkl.gagyebu.ui.components.MascotMood
import com.dokkl.gagyebu.util.formatWon
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val cardModifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)

/** 저금이 리포트: 마스코트가 이번 달 지출을 몇 문장으로 정리해 준다 */
@Composable
fun ReportCard(report: MonthlyReport) {
    Card(
        cardModifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Mascot(if (report.spentLess == true) MascotMood.CHEER else MascotMood.HAPPY, size = 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("저금이 리포트", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(report.headline, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                report.lines.forEach { line ->
                    Text("• $line", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("M/d")

/** 매달 나가는 돈: 구독·통신비처럼 매달 비슷하게 나가는 지출 */
@Composable
fun RecurringCard(items: List<RecurringExpense>) {
    Card(cardModifier) {
        Column(Modifier.padding(16.dp)) {
            Text("매달 나가는 돈 🔁", style = MaterialTheme.typography.titleSmall)
            Text(
                "${items.size}건, 한 달에 약 ${formatWon(items.sumOf { it.amount })}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.padding(top = 4.dp))
            items.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.categoryEmoji.ifBlank { "•" })
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.merchant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "매달 ${item.dayOfMonth}일쯤, ${item.months}달째 · 다음 ${item.nextDate.format(dayFormat)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(formatWon(item.amount), fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

private val timeFormat = DateTimeFormatter.ofPattern("M/d HH:mm")

private fun InsightTx.whenLabel(): String =
    occurredAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(timeFormat) } ?: date.format(dayFormat)

/** 혹시 두 번 결제됐나요? 같은 곳, 같은 금액이 짧은 간격으로 두 번 기록된 내역 */
@Composable
fun DuplicateCard(
    items: List<DuplicateSuspect>,
    onOpen: (transactionId: Long) -> Unit,
    onDismiss: (DuplicateSuspect) -> Unit,
) {
    Card(
        cardModifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "혹시 두 번 결제됐나요? 🤔",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                "같은 곳에서 같은 금액이 짧은 간격으로 두 번 기록됐어요. 실제로 두 번 산 게 아니라면 하나를 지워 주세요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            items.forEachIndexed { index, pair ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Column(Modifier.padding(top = 8.dp)) {
                    Text(
                        "${pair.second.merchant} ${formatWon(pair.second.amount)}",
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    listOf(pair.first, pair.second).forEach { tx ->
                        Text(
                            "${tx.whenLabel()} 기록 보기 ›",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .clickable(onClickLabel = "내역 열기") { onOpen(tx.id) }
                                .padding(vertical = 4.dp),
                        )
                    }
                    TextButton(onClick = { onDismiss(pair) }, modifier = Modifier.align(Alignment.End)) {
                        Text("두 번 산 게 맞아요")
                    }
                }
            }
        }
    }
}
