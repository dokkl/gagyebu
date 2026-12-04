package com.dokkl.gagyebu.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.data.local.TransactionWithCategory
import com.dokkl.gagyebu.domain.TransactionType
import com.dokkl.gagyebu.ui.theme.ExpenseColor
import com.dokkl.gagyebu.ui.theme.IncomeColor
import com.dokkl.gagyebu.util.foreignLabel
import com.dokkl.gagyebu.util.formatWon
import com.dokkl.gagyebu.util.installmentLabel
import com.dokkl.gagyebu.util.needsKrwAmount
import com.dokkl.gagyebu.util.paymentMethodLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("M/d HH:mm")

@Composable
fun InboxScreen(
    onEdit: (Long) -> Unit,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("확인 대기 ${items.size}건", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (items.isNotEmpty()) {
                // 원화 금액이 없는 해외 결제는 모두 확정에서 빠진다
                TextButton(onClick = viewModel::confirmAll) { Text("모두 확정") }
            }
        }

        if (items.isEmpty()) {
            Text(
                "자동 인식된 결제 내역이 여기에 쌓입니다.\n" +
                    "확정해야 내역과 통계에 반영됩니다.\n\n" +
                    "아직 설정하지 않았다면 설정 탭에서 알림 접근을 허용해 주세요.",
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.transaction.id }) { item ->
                PendingCard(
                    item = item,
                    onConfirm = { viewModel.confirm(item) },
                    onDismiss = { viewModel.dismiss(item) },
                    onEdit = { onEdit(item.transaction.id) },
                )
            }
        }
    }
}

@Composable
private fun PendingCard(
    item: TransactionWithCategory,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
) {
    val tx = item.transaction
    val isIncome = tx.type == TransactionType.INCOME
    val time = Instant.ofEpochMilli(tx.occurredAt ?: tx.createdAt).atZone(ZoneId.systemDefault()).format(timeFormatter)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                listOfNotNull(tx.institution, tx.paymentMethodLabel(), time).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.padding(top = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(Color(item.category.color), CircleShape))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (tx.isCancellation) "승인취소 · ${tx.merchant ?: "가맹점 미상"}" else tx.merchant ?: "가맹점 미상",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(item.category.name, tx.foreignLabel(), tx.installmentLabel()).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    text = when {
                        tx.needsKrwAmount -> "원화 미정"
                        tx.isCancellation && tx.amount == 0L -> "취소"
                        tx.isCancellation -> "취소 ${formatWon(tx.amount)}"
                        isIncome -> "+${formatWon(tx.amount)}"
                        else -> "-${formatWon(tx.amount)}"
                    },
                    color = if (isIncome) IncomeColor else ExpenseColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (tx.needsKrwAmount) {
                Text(
                    "해외 결제는 청구된 원화 금액을 입력해야 확정할 수 있습니다. 카드 명세서나 앱에서 확인 후 [수정]을 눌러 입력하세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (tx.isCancellation) {
                Text(
                    if (tx.cancelsTransactionId != null) "반영하면 원래 결제 내역이 함께 삭제됩니다."
                    else "원래 결제 내역을 찾지 못했습니다. 반영하면 이 알림만 지워집니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss) { Text("무시") }
                if (!tx.isCancellation) {
                    OutlinedButton(onClick = onEdit) { Text("수정") }
                }
                Button(onClick = onConfirm, enabled = !tx.needsKrwAmount) {
                    Text(if (tx.isCancellation) "반영" else "확정")
                }
            }
        }
    }
}
