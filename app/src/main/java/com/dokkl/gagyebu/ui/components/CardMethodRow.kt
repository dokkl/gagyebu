package com.dokkl.gagyebu.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dokkl.gagyebu.domain.PaymentMethod

/** 내 카드 한 줄: "신한카드 0123  [신용] [체크]". 고르면 그 카드의 결제는 모두 그 결제수단으로 기록된다 */
@Composable
fun CardMethodRow(
    label: String,
    selected: PaymentMethod?,
    onSelect: (PaymentMethod) -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        listOf(PaymentMethod.CREDIT_CARD to "신용", PaymentMethod.CHECK_CARD to "체크").forEach { (method, text) ->
            FilterChip(selected = selected == method, onClick = { onSelect(method) }, label = { Text(text) })
        }
        if (onClear != null) TextButton(onClick = onClear) { Text("삭제") }
    }
}
