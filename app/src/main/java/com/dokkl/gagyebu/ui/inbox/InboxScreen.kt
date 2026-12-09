package com.dokkl.gagyebu.ui.inbox

import com.dokkl.gagyebu.capture.CaptureProcessor
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.dokkl.gagyebu.ui.components.pressBounce
import com.dokkl.gagyebu.ui.components.confirmHaptic
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokkl.gagyebu.ui.components.MascotMood
import com.dokkl.gagyebu.ui.components.EmptyState
import com.dokkl.gagyebu.ui.components.CategoryBadge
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
            Text(if (items.isEmpty()) "확인 대기" else "확인 대기 ${items.size}건", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (items.isNotEmpty()) {
                // 원화 금액이 없는 해외 결제는 모두 확정에서 빠진다
                val view = LocalView.current
                TextButton(onClick = { view.confirmHaptic(); viewModel.confirmAll() }) { Text("모두 확정") }
            }
        }

        if (items.isEmpty()) {
            EmptyState(
                title = "확인할 내역이 없어요",
                message = "저금이가 자동 인식한 결제 내역을 여기에 모아 둘게요.\n확정해야 내역과 통계에 반영돼요.\n\n" +
                    "아직 설정하지 않았다면 설정 탭에서 알림 접근을 허용해 주세요.",
                mood = MascotMood.HAPPY,
                modifier = Modifier.padding(top = 32.dp),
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
                CategoryBadge(item.category.emoji, item.category.color, size = 36.dp)
                Spacer(Modifier.width(12.dp))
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
            tx.aiAssist?.let { mark ->
                Text(
                    when (mark) {
                        CaptureProcessor.AI_PARSED -> "✨ 처음 보는 알림이라 AI가 읽었어요. 금액과 가맹점이 맞는지 꼭 확인해 주세요."
                        CaptureProcessor.AI_MERCHANT -> "✨ 가맹점은 AI가 알림에서 찾았어요. 맞는지 확인해 주세요."
                        else -> "✨ 카테고리는 AI 추천이에요. 맞으면 확정, 다르면 [수정]으로 바꿔 주세요."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (tx.needsKrwAmount) {
                Text(
                    "해외 결제는 청구된 원화 금액을 입력해야 확정할 수 있어요. 카드 명세서나 앱에서 확인한 뒤 [수정]을 눌러 입력해 주세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (tx.isCancellation) {
                Text(
                    if (tx.cancelsTransactionId != null) "반영하면 원래 결제 내역이 함께 삭제돼요."
                    else "원래 결제 내역을 찾지 못했어요. 반영하면 이 알림만 지워져요.",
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
                val view = LocalView.current
                val confirmSource = remember { MutableInteractionSource() }
                Button(
                    onClick = { view.confirmHaptic(); onConfirm() },
                    enabled = !tx.needsKrwAmount,
                    interactionSource = confirmSource,
                    modifier = Modifier.pressBounce(confirmSource),
                ) {
                    Text(if (tx.isCancellation) "반영" else "확정")
                }
            }
        }
    }
}
